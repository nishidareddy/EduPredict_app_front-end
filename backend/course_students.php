<?php
/**
 * EduPredict - Course Students API
 * Returns students enrolled in a course with risk levels, trends, and alerts
 * 
 * GET /course_students.php?course_id=X
 * 
 * TRENDS LOGIC:
 * - Compares current analysis snapshot vs previous snapshot
 * - Shows class-level and student-level trends
 * - Generates automatic alerts for risk shifts
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

$data = [];

// Get course info
$stmt = $conn->prepare("SELECT * FROM courses WHERE course_id = ?");
$stmt->bind_param("i", $course_id);
$stmt->execute();
$course = $stmt->get_result()->fetch_assoc();

if (!$course) {
    sendResponse("error", null, "Course not found");
}

$data['course'] = $course;

// Get accurate student count from course_students table
$stmt = $conn->prepare("SELECT COUNT(DISTINCT cs.student_id) as count FROM course_students cs WHERE cs.course_id = ?");
$stmt->bind_param("i", $course_id);
$stmt->execute();
$countResult = $stmt->get_result()->fetch_assoc();
$data['total_students'] = intval($countResult['count']);

// ============================================
// TRENDS LOGIC: Get Latest 2 Analysis Snapshots
// ============================================
$trends = [
    'has_analysis' => false,
    'has_comparison' => false,
    'current_analysis_id' => null,
    'previous_analysis_id' => null,
    'current_analysis_date' => null,
    'previous_analysis_date' => null,
    
    // Attendance Trends
    'avg_attendance' => 0,
    'prev_avg_attendance' => null,
    'attendance_change' => 0,
    'attendance_improved_count' => 0,
    'attendance_declined_count' => 0,
    'attendance_unchanged_count' => 0,
    'below_attendance_threshold' => 0,  // Below 75%
    
    // Marks Trends
    'avg_marks' => 0,
    'prev_avg_marks' => null,
    'marks_change' => 0,
    'marks_improved_count' => 0,
    'marks_declined_count' => 0,
    'marks_unchanged_count' => 0,
    'below_marks_threshold' => 0,  // Below 50%
    
    // Risk Movement
    'risk_improved_count' => 0,
    'risk_worsened_count' => 0,
    'risk_unchanged_count' => 0
];

$alerts = [];

// Get latest 2 analysis snapshots for this course
$ahStmt = $conn->prepare("SELECT * FROM analysis_history WHERE course_id = ? ORDER BY analysis_id DESC LIMIT 2");
$ahStmt->bind_param("i", $course_id);
$ahStmt->execute();
$analysisSnapshots = $ahStmt->get_result()->fetch_all(MYSQLI_ASSOC);

$currentAnalysis = null;
$previousAnalysis = null;

if (count($analysisSnapshots) >= 1) {
    $trends['has_analysis'] = true;
    $currentAnalysis = $analysisSnapshots[0];
    $trends['current_analysis_id'] = $currentAnalysis['analysis_id'];
    $trends['current_analysis_date'] = $currentAnalysis['created_at'];
    $trends['avg_attendance'] = round(floatval($currentAnalysis['avg_attendance']), 1);
    $trends['avg_marks'] = round(floatval($currentAnalysis['avg_marks']), 1);
}

if (count($analysisSnapshots) >= 2) {
    $trends['has_comparison'] = true;
    $previousAnalysis = $analysisSnapshots[1];
    $trends['previous_analysis_id'] = $previousAnalysis['analysis_id'];
    $trends['previous_analysis_date'] = $previousAnalysis['created_at'];
    $trends['prev_avg_attendance'] = round(floatval($previousAnalysis['avg_attendance']), 1);
    $trends['prev_avg_marks'] = round(floatval($previousAnalysis['avg_marks']), 1);
    
    // Calculate class-level changes
    $trends['attendance_change'] = round($trends['avg_attendance'] - $trends['prev_avg_attendance'], 1);
    $trends['marks_change'] = round($trends['avg_marks'] - $trends['prev_avg_marks'], 1);
}

// ============================================
// Get Students with Snapshot-Based Data
// ============================================
$query = "
    SELECT 
        s.*,
        (SELECT ar.attendance FROM academic_records ar 
         WHERE ar.student_id = s.student_id AND ar.course_id = ? 
         ORDER BY ar.record_id DESC LIMIT 1) as attendance,
        (SELECT ar.marks FROM academic_records ar 
         WHERE ar.student_id = s.student_id AND ar.course_id = ? 
         ORDER BY ar.record_id DESC LIMIT 1) as marks,
        (SELECT ar.attempts FROM academic_records ar 
         WHERE ar.student_id = s.student_id AND ar.course_id = ? 
         ORDER BY ar.record_id DESC LIMIT 1) as attempts,
        (SELECT ar.fee_paid FROM academic_records ar 
         WHERE ar.student_id = s.student_id AND ar.course_id = ? 
         ORDER BY ar.record_id DESC LIMIT 1) as fee_paid,
        (SELECT rs.risk_level FROM risk_status rs 
         WHERE rs.student_id = s.student_id AND rs.course_id = ? 
         ORDER BY rs.risk_id DESC LIMIT 1) as risk_level,
        (SELECT rs.risk_score FROM risk_status rs 
         WHERE rs.student_id = s.student_id AND rs.course_id = ? 
         ORDER BY rs.risk_id DESC LIMIT 1) as risk_score,
        (SELECT rs.snapshot_attendance FROM risk_status rs 
         WHERE rs.student_id = s.student_id AND rs.course_id = ? 
         ORDER BY rs.risk_id DESC LIMIT 1) as current_snapshot_attendance,
        (SELECT rs.snapshot_marks FROM risk_status rs 
         WHERE rs.student_id = s.student_id AND rs.course_id = ? 
         ORDER BY rs.risk_id DESC LIMIT 1) as current_snapshot_marks,
        (SELECT rs.risk_factors FROM risk_status rs 
         WHERE rs.student_id = s.student_id AND rs.course_id = ? 
         ORDER BY rs.risk_id DESC LIMIT 1) as risk_factors,
        (SELECT cses.status FROM counselling_sessions cses 
         WHERE cses.student_id = s.student_id AND cses.course_id = ? AND cses.faculty_cleared = 0
         ORDER BY cses.session_id DESC LIMIT 1) as counselling_status
    FROM students s
    WHERE s.student_id IN (SELECT cs.student_id FROM course_students cs WHERE cs.course_id = ?)
    ORDER BY 
        CASE (SELECT rs3.risk_level FROM risk_status rs3 
              WHERE rs3.student_id = s.student_id AND rs3.course_id = ? 
              ORDER BY rs3.risk_id DESC LIMIT 1)
            WHEN 'HIGH' THEN 1
            WHEN 'MEDIUM' THEN 2
            WHEN 'LOW' THEN 3
            ELSE 4
        END,
        s.name ASC
";

$stmt = $conn->prepare($query);
$stmt->bind_param("iiiiiiiiiiii", $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id, $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

// ============================================
// Student-Level Trend Computation (Comparison Mode)
// ============================================
if ($trends['has_comparison'] && $currentAnalysis && $previousAnalysis) {
    $currentAnalysisId = $currentAnalysis['analysis_id'];
    $previousAnalysisId = $previousAnalysis['analysis_id'];
    
    foreach ($students as &$student) {
        $studentId = $student['student_id'];
        
        // Get current snapshot data (from latest analysis)
        $currStmt = $conn->prepare("
            SELECT snapshot_attendance, snapshot_marks, risk_level 
            FROM risk_status 
            WHERE student_id = ? AND course_id = ? AND analysis_id = ?
        ");
        $currStmt->bind_param("iii", $studentId, $course_id, $currentAnalysisId);
        $currStmt->execute();
        $currData = $currStmt->get_result()->fetch_assoc();
        
        // Get previous snapshot data
        $prevStmt = $conn->prepare("
            SELECT snapshot_attendance, snapshot_marks, risk_level 
            FROM risk_status 
            WHERE student_id = ? AND course_id = ? AND analysis_id = ?
        ");
        $prevStmt->bind_param("iii", $studentId, $course_id, $previousAnalysisId);
        $prevStmt->execute();
        $prevData = $prevStmt->get_result()->fetch_assoc();
        
        // Calculate changes
        $student['attendance_change'] = 0;
        $student['marks_change'] = 0;
        $student['risk_change'] = null;  // 'improved', 'worsened', 'same', null
        
        if ($currData && $prevData) {
            // Attendance change
            $currAtt = floatval($currData['snapshot_attendance'] ?? 0);
            $prevAtt = floatval($prevData['snapshot_attendance'] ?? 0);
            $student['attendance_change'] = round($currAtt - $prevAtt, 1);
            
            if ($student['attendance_change'] > 2) {
                $trends['attendance_improved_count']++;
            } else if ($student['attendance_change'] < -2) {
                $trends['attendance_declined_count']++;
            } else {
                $trends['attendance_unchanged_count']++;
            }
            
            // Marks change
            $currMarks = floatval($currData['snapshot_marks'] ?? 0);
            $prevMarks = floatval($prevData['snapshot_marks'] ?? 0);
            $student['marks_change'] = round($currMarks - $prevMarks, 1);
            
            if ($student['marks_change'] > 2) {
                $trends['marks_improved_count']++;
            } else if ($student['marks_change'] < -2) {
                $trends['marks_declined_count']++;
            } else {
                $trends['marks_unchanged_count']++;
            }
            
            // Risk level change
            $currRisk = $currData['risk_level'];
            $prevRisk = $prevData['risk_level'];
            $riskOrder = ['SAFE' => 0, 'LOW' => 1, 'MEDIUM' => 2, 'HIGH' => 3];
            
            $currRiskVal = $riskOrder[$currRisk] ?? 0;
            $prevRiskVal = $riskOrder[$prevRisk] ?? 0;
            
            if ($currRiskVal < $prevRiskVal) {
                $student['risk_change'] = 'improved';
                $trends['risk_improved_count']++;
            } else if ($currRiskVal > $prevRiskVal) {
                $student['risk_change'] = 'worsened';
                $trends['risk_worsened_count']++;
            } else {
                $student['risk_change'] = 'same';
                $trends['risk_unchanged_count']++;
            }
        }
        
        // Threshold checks (current data)
        $currAttendance = floatval($student['attendance'] ?? 0);
        $currMarks = floatval($student['marks'] ?? 0);
        
        if ($currAttendance > 0 && $currAttendance < 75) {
            $trends['below_attendance_threshold']++;
        }
        if ($currMarks > 0 && $currMarks < 50) {
            $trends['below_marks_threshold']++;
        }
    }
    unset($student); // Break reference
}

// ============================================
// Generate Important Alerts (Comparison Mode Only)
// ============================================
if ($trends['has_comparison']) {
    // Risk worsening alerts
    if ($trends['risk_worsened_count'] > 0) {
        $alerts[] = [
            'type' => 'danger',
            'icon' => '🔴',
            'message' => $trends['risk_worsened_count'] . ' student(s) moved to higher risk level'
        ];
    }
    
    // Risk improvement alerts
    if ($trends['risk_improved_count'] > 0) {
        $alerts[] = [
            'type' => 'success',
            'icon' => '🟢',
            'message' => $trends['risk_improved_count'] . ' student(s) improved to lower risk level'
        ];
    }
    
    // Attendance decline alerts
    if ($trends['attendance_declined_count'] > 0) {
        $alerts[] = [
            'type' => 'warning',
            'icon' => '🟡',
            'message' => $trends['attendance_declined_count'] . ' student(s) had attendance decline'
        ];
    }
    
    // Marks decline alerts
    if ($trends['marks_declined_count'] > 0) {
        $alerts[] = [
            'type' => 'warning',
            'icon' => '🟡',
            'message' => $trends['marks_declined_count'] . ' student(s) had marks decline'
        ];
    }
    
    // Below threshold alerts
    if ($trends['below_attendance_threshold'] > 0) {
        $alerts[] = [
            'type' => 'danger',
            'icon' => '⚠️',
            'message' => $trends['below_attendance_threshold'] . ' student(s) below 75% attendance threshold'
        ];
    }
    
    if ($trends['below_marks_threshold'] > 0) {
        $alerts[] = [
            'type' => 'danger',
            'icon' => '⚠️',
            'message' => $trends['below_marks_threshold'] . ' student(s) below 50% marks threshold'
        ];
    }
    
    // Class-level trend alerts
    if ($trends['attendance_change'] < -5) {
        $alerts[] = [
            'type' => 'danger',
            'icon' => '📉',
            'message' => 'Class average attendance dropped by ' . abs($trends['attendance_change']) . '%'
        ];
    }
    
    if ($trends['marks_change'] < -5) {
        $alerts[] = [
            'type' => 'danger',
            'icon' => '📉',
            'message' => 'Class average marks dropped by ' . abs($trends['marks_change']) . '%'
        ];
    }
} else if ($trends['has_analysis']) {
    // First analysis - Calculate thresholds from current data
    $belowAtt = 0;
    $belowMarks = 0;
    foreach ($students as $student) {
        if (floatval($student['attendance'] ?? 0) > 0 && floatval($student['attendance']) < 75) {
            $belowAtt++;
        }
        if (floatval($student['marks'] ?? 0) > 0 && floatval($student['marks']) < 50) {
            $belowMarks++;
        }
    }
    $trends['below_attendance_threshold'] = $belowAtt;
    $trends['below_marks_threshold'] = $belowMarks;
}

$data['students'] = $students;
$data['trends'] = $trends;
$data['alerts'] = $alerts;

// Count by risk level
$safe_count = 0;
$low_count = 0;
$medium_count = 0;
$high_count = 0;

foreach ($students as $student) {
    switch ($student['risk_level']) {
        case 'HIGH':
            $high_count++;
            break;
        case 'MEDIUM':
            $medium_count++;
            break;
        case 'LOW':
            $low_count++;
            break;
        default:
            $safe_count++;
    }
}

$data['safe_count'] = $safe_count;
$data['low_risk_count'] = $low_count;
$data['medium_risk_count'] = $medium_count;
$data['high_risk_count'] = $high_count;

sendResponse("success", $data);
?>
