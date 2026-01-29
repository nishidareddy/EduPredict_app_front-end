<?php
/**
 * EduPredict - Course Students API (Faculty)
 * List students with academic data, trends (comparing previous vs current), and alerts
 * 
 * GET /faculty_course_students.php?course_id=X&filter=all|high|medium|low|safe
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;
$filter = isset($_GET['filter']) ? strtoupper($_GET['filter']) : 'ALL';

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

// STRICT COUNT: Get total enrolled students for this course directly from DB
$countStmt = $conn->prepare("SELECT COUNT(DISTINCT student_id) as total FROM course_students WHERE course_id = ?");
$countStmt->bind_param("i", $course_id);
$countStmt->execute();
$total_students_db = $countStmt->get_result()->fetch_assoc()['total'];

// Get course info
$courseStmt = $conn->prepare("SELECT course_id, course_name, course_code FROM courses WHERE course_id = ?");
$courseStmt->bind_param("i", $course_id);
$courseStmt->execute();
$course = $courseStmt->get_result()->fetch_assoc();

// --- FETCH ANALYSIS HISTORY ---
// Get Last 2 Analysis Runs
$hQuery = "SELECT analysis_id, avg_attendance, avg_marks, created_at FROM analysis_history WHERE course_id = ? ORDER BY created_at DESC LIMIT 2";
$hStmt = $conn->prepare($hQuery);
$hStmt->bind_param("i", $course_id);
$hStmt->execute();
$history = $hStmt->get_result()->fetch_all(MYSQLI_ASSOC);

$current_analysis = $history[0] ?? null;
$previous_analysis = $history[1] ?? null;

$current_analysis_id = $current_analysis['analysis_id'] ?? 0;
$previous_analysis_id = $previous_analysis['analysis_id'] ?? 0;
$is_first_run = ($previous_analysis_id == 0);

// Extract previous averages for trend calculation (FIX: these were missing!)
$prev_att = ($previous_analysis) ? floatval($previous_analysis['avg_attendance']) : 0;
$prev_mrk = ($previous_analysis) ? floatval($previous_analysis['avg_marks']) : 0;

// Get students with current and previous status based on Analysis IDs
$query = "
    SELECT DISTINCT
        s.student_id, s.reg_no, s.name, s.department, s.year, s.mentor_id,
        ar.attendance, ar.marks, ar.attempts, ar.fee_paid, ar.updated_at as record_date,
        rs.risk_level, rs.risk_reason, rs.risk_score,
        COALESCE(rs.counselling_status, 'NOT_SENT') as counselling_status,
        prev_rs.risk_level as previous_risk_level

    FROM course_students cs
    JOIN students s ON s.student_id = cs.student_id
    
    -- Join Academic Record
    LEFT JOIN academic_records ar ON ar.student_id = s.student_id AND ar.course_id = cs.course_id
    
    -- Join CURRENT Risk Status (Must filter by latest analysis_id for this course)
    LEFT JOIN risk_status rs ON rs.student_id = s.student_id AND rs.course_id = cs.course_id AND rs.analysis_id = ?
    
    -- Join PREVIOUS Risk Status
    LEFT JOIN risk_status prev_rs ON prev_rs.student_id = s.student_id AND prev_rs.course_id = cs.course_id AND prev_rs.analysis_id = ?
    
    WHERE cs.course_id = ?
";

if ($filter !== 'ALL') {
    $query .= " AND rs.risk_level = '$filter'";
}

$query .= " ORDER BY FIELD(rs.risk_level, 'HIGH', 'MEDIUM', 'LOW', 'SAFE'), s.name";

$stmt = $conn->prepare($query);
$stmt->bind_param("iii", $current_analysis_id, $previous_analysis_id, $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

// ... (Existing counters init logic) ...
// Initialize counters
$risk_counts = ['HIGH' => 0, 'MEDIUM' => 0, 'LOW' => 0, 'SAFE' => 0];
$risk_shifts = [
    'safe_to_low' => 0, 'safe_to_medium' => 0, 'safe_to_high' => 0,
    'low_to_medium' => 0, 'low_to_high' => 0,
    'medium_to_high' => 0,
    'high_to_medium' => 0, 'high_to_low' => 0, 'high_to_safe' => 0,
    'medium_to_low' => 0, 'medium_to_safe' => 0,
    'low_to_safe' => 0,
    'newly_at_risk' => 0
];

// Attendance/Marks analysis
$current_attendance_sum = 0; $current_marks_sum = 0;
$students_with_current_data = 0;

$attendance_below_75 = 0;
$marks_below_40 = 0;
$fee_pending = 0;
$has_attempts_data = false;
$has_fee_data = false;
$arrear_count = 0;

foreach ($students as &$student) {
    // Current Risk
    $current_risk = $student['risk_level'] ? $student['risk_level'] : 'SAFE';
    $student['risk_level'] = $current_risk;
    
    // Previous Risk (Only if comparative analysis exists)
    $previous_risk = $is_first_run ? $current_risk : ($student['previous_risk_level'] ?? 'SAFE');
    
    if (isset($risk_counts[$current_risk])) {
        $risk_counts[$current_risk]++;
    } else {
        $risk_counts['SAFE']++; // Default catch
    }
    
    // Track risk shifts (Only if NOT first run)
    if (!$is_first_run && $previous_risk && $previous_risk !== $current_risk) {
        $shift_key = strtolower($previous_risk) . '_to_' . strtolower($current_risk);
        if (isset($risk_shifts[$shift_key])) {
            $risk_shifts[$shift_key]++;
        }
        
        // Newly at risk check
        if (($current_risk === 'HIGH' || $current_risk === 'MEDIUM') && 
            ($previous_risk === 'SAFE' || $previous_risk === 'LOW')) {
            $risk_shifts['newly_at_risk']++;
        }
    }
    
    // Totals for local fallback (if history table empty or incorrect)
    if ($student['attendance'] !== null || $student['marks'] !== null) {
        $current_attendance_sum += floatval($student['attendance'] ?? 0);
        $current_marks_sum += floatval($student['marks'] ?? 0);
        $students_with_current_data++;
        
        if (floatval($student['attendance'] ?? 100) < 75) $attendance_below_75++;
        if (floatval($student['marks'] ?? 100) < 40) $marks_below_40++;
    }
    
    // Fee/Attempts logic (Unchanged)
    if (isset($student['fee_paid']) && $student['fee_paid'] !== null) {
        $has_fee_data = true;
        if ($student['fee_paid'] == 0) $fee_pending++;
    }
    if (isset($student['attempts']) && $student['attempts'] !== null) {
        $has_attempts_data = true;
        if ($student['attempts'] > 1) $arrear_count++;
    }

    // ... (Counselling logic remains same below, handled by original code block or next chunk)
    // Fetch counselling status (EXCLUDE 'failed' status - never show to faculty)
    $counsellingStmt = $conn->prepare("SELECT status, created_at, scheduled_date, scheduled_time, request_reason FROM counselling_sessions WHERE student_id = ? AND status != 'failed' ORDER BY created_at DESC LIMIT 1");
    $counsellingStmt->bind_param("i", $student['student_id']);
    $counsellingStmt->execute();
    $cSession = $counsellingStmt->get_result()->fetch_assoc();
    
    if ($cSession) {
        $status = strtoupper($cSession['status']);
        if ($status === 'REQUESTED' || $status === 'PENDING') {
            $student['counselling_status'] = 'SENT';
        } else if ($status === 'SCHEDULED') {
            $student['counselling_status'] = 'ACCEPTED';
        } else if ($status === 'COMPLETED') {
            $student['counselling_status'] = 'COMPLETED';
        } else if ($status === 'REJECTED') {
            $student['counselling_status'] = 'REJECTED';
        } else {
            $student['counselling_status'] = 'NOT_SENT';
        }
        $student['counselling_date'] = $cSession['created_at'];
        $student['scheduled_date'] = $cSession['scheduled_date'];
        $student['scheduled_time'] = $cSession['scheduled_time'];
    } else {
        $student['counselling_status'] = 'NOT_SENT';
    }
}
unset($student);

// --- CLASS TREND CALCULATION ---

// Current Averages (Trust History Table as Source of Truth)
$curr_att = ($current_analysis) ? floatval($current_analysis['avg_attendance']) : 0;
$curr_mrk = ($current_analysis) ? floatval($current_analysis['avg_marks']) : 0;

// Fallback to runtime calculation only if history is missing (should not happen after analysis)
if ($curr_att == 0 && $students_with_current_data > 0) {
    $curr_att = round($current_attendance_sum / $students_with_current_data, 1);
}
if ($curr_mrk == 0 && $students_with_current_data > 0) {
    $curr_mrk = round($current_marks_sum / $students_with_current_data, 1);
}

$att_change = ($is_first_run || $prev_att == 0) ? 0 : round($curr_att - $prev_att, 1);
$mrk_change = ($is_first_run || $prev_mrk == 0) ? 0 : round($curr_mrk - $prev_mrk, 1);

// Build trends object
$attendance_summary = 'No Data';
if ($curr_att > 0) {
    if ($curr_att >= 85) $attendance_summary = 'Good';
    elseif ($curr_att >= 75) $attendance_summary = 'Warning';
    else $attendance_summary = 'Critical';
}

$marks_summary = 'No Data';
if ($curr_mrk > 0) {
    if ($curr_mrk >= 75) $marks_summary = 'Good';
    elseif ($curr_mrk >= 50) $marks_summary = 'Warning';
    else $marks_summary = 'Critical';
}

// Build flat trends object for frontend compatibility
$trends = [
    'has_analysis' => ($current_analysis_id > 0),
    'has_comparison' => (!$is_first_run),
    
    // Attendance
    'avg_attendance' => $curr_att,
    'prev_attendance' => $prev_att,
    'attendance_change' => $att_change,
    'below_attendance_threshold' => $attendance_below_75,
    'attendance_summary' => $attendance_summary,
    
    // Marks
    'avg_marks' => $curr_mrk,
    'prev_marks' => $prev_mrk,
    'marks_change' => $mrk_change,
    'below_marks_threshold' => $marks_below_40,
    'marks_summary' => $marks_summary,
    
    // Improvement Tracking (Calculated from risk shift counters)
    'attendance_improved_count' => ($risk_shifts['high_to_medium'] + $risk_shifts['medium_to_low'] + $risk_shifts['low_to_safe']),
    'attendance_declined_count' => ($risk_shifts['safe_to_low'] + $risk_shifts['low_to_medium'] + $risk_shifts['medium_to_high']),
    'marks_improved_count' => ($risk_shifts['high_to_medium'] + $risk_shifts['medium_to_low'] + $risk_shifts['low_to_safe']), // Simplified mapping
    'marks_declined_count' => ($risk_shifts['safe_to_low'] + $risk_shifts['low_to_medium'] + $risk_shifts['medium_to_high']),
    
    // Legacy support
    'attendance' => ['current_average' => $curr_att, 'change' => $att_change],
    'marks' => ['current_average' => $curr_mrk, 'change' => $mrk_change]
];

// Build alerts
$alerts = [];

// Risk shift alerts
if ($risk_shifts['newly_at_risk'] > 0) {
    $alerts[] = $risk_shifts['newly_at_risk'] . " student(s) newly moved to At-Risk";
}
if ($risk_shifts['safe_to_high'] > 0) {
    $alerts[] = $risk_shifts['safe_to_high'] . " student(s) shifted from Safe to High Risk";
}
if ($risk_shifts['safe_to_medium'] > 0) {
    $alerts[] = $risk_shifts['safe_to_medium'] . " student(s) shifted from Safe to Medium Risk";
}
if ($risk_shifts['low_to_high'] > 0) {
    $alerts[] = $risk_shifts['low_to_high'] . " student(s) shifted from Low to High Risk";
}
if ($risk_shifts['medium_to_high'] > 0) {
    $alerts[] = $risk_shifts['medium_to_high'] . " student(s) escalated from Medium to High Risk";
}

// Attendance/Marks alerts
if ($att_change < -5) {
    $alerts[] = "Attendance dropped by " . abs($att_change) . "% compared to previous";
}
if ($mrk_change < -5) {
    $alerts[] = "Marks dropped by " . abs($mrk_change) . "% compared to previous";
}
if ($attendance_below_75 > 0) {
    $alerts[] = $attendance_below_75 . " student(s) with attendance below 75%";
}
if ($marks_below_40 > 0) {
    $alerts[] = $marks_below_40 . " student(s) with marks below 40%";
}

// Fee/Attempts alerts
if ($has_fee_data && $fee_pending > 0) {
    $alerts[] = $fee_pending . " student(s) with pending fee";
}
if ($has_attempts_data && $arrear_count > 0) {
    $alerts[] = $arrear_count . " student(s) with arrears (attempts > 1)";
}

// === DATA INTEGRITY VALIDATION (Slot-J Rule) ===
$risk_sum = $risk_counts['SAFE'] + $risk_counts['LOW'] + $risk_counts['MEDIUM'] + $risk_counts['HIGH'];
$students_in_response = count($students);
$integrity_ok = ($total_students_db == $students_in_response); // Strict check

// If analysis hasn't run yet, risk_sum will be 0 - that's OK
// But if analysis HAS run, risk_sum should match
if ($risk_sum > 0 && $risk_sum != $students_in_response) {
    // Log issue for debugging (should not happen if code is correct)
    error_log("DATA INTEGRITY WARNING: Course $course_id - Risk sum ($risk_sum) != Students ($students_in_response)");
}

sendResponse("success", [
    "course" => $course,
    "students" => $students,
    "total_students" => $total_students_db, // Use Strict DB Count (Unique)
    "risk_counts" => $risk_counts,
    "risk_shifts" => $risk_shifts,
    "trends" => $trends,
    "alerts" => $alerts,
    // Legacy fields
    "safe_count" => $risk_counts['SAFE'],
    "low_risk_count" => $risk_counts['LOW'],
    "medium_risk_count" => $risk_counts['MEDIUM'],
    "high_risk_count" => $risk_counts['HIGH'],
    // Integrity check (for debugging)
    "_integrity" => $integrity_ok
]);
?>
