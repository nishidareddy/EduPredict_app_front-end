<?php
/**
 * EduPredict - Generate Reports API (Faculty)
 * Generates various reports - JSON or downloadable CSV
 * 
 * GET /reports.php?type=course_summary|at_risk|counselling&course_id=X&format=json|csv
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$type = isset($_GET['type']) ? $_GET['type'] : '';
$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;
$user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;
$format = isset($_GET['format']) ? $_GET['format'] : 'json';

switch ($type) {
    case 'course_summary':
        if (empty($course_id)) {
            sendResponse("error", null, "Course ID is required");
        }
        
        // Get course details
        $stmt = $conn->prepare("SELECT * FROM courses WHERE course_id = ?");
        $stmt->bind_param("i", $course_id);
        $stmt->execute();
        $course = $stmt->get_result()->fetch_assoc();
        
        // Get student counts by risk (LATEST Only)
        $risk_summary = ['SAFE' => 0, 'LOW' => 0, 'MEDIUM' => 0, 'HIGH' => 0];
        
        $sql = "
            SELECT rs.risk_level, COUNT(*) as count 
            FROM risk_status rs
            WHERE rs.course_id = $course_id
            AND rs.risk_id = (
                SELECT MAX(rs2.risk_id) 
                FROM risk_status rs2 
                WHERE rs2.student_id = rs.student_id 
                AND rs2.course_id = rs.course_id
            )
            GROUP BY rs.risk_level
        ";
        $result = $conn->query($sql);
        while ($row = $result->fetch_assoc()) {
            $risk_summary[$row['risk_level']] = $row['count'];
        }
        
        // Get average attendance and marks
        $result = $conn->query("SELECT AVG(attendance) as avg_attendance, AVG(marks) as avg_marks FROM academic_records WHERE course_id = $course_id");
        $averages = $result->fetch_assoc();
        
        // Get counselling stats
        $counselling_stats = ['total' => 0, 'pending' => 0, 'completed' => 0];
        $result = $conn->query("
            SELECT cs.status, COUNT(*) as count 
            FROM counselling_sessions cs
            JOIN students s ON cs.student_id = s.student_id
            JOIN course_students cst ON s.student_id = cst.student_id AND cst.course_id = $course_id
            GROUP BY cs.status
        ");
        while ($row = $result->fetch_assoc()) {
            $counselling_stats['total'] += $row['count'];
            if (in_array($row['status'], ['requested', 'pending', 'scheduled'])) {
                $counselling_stats['pending'] += $row['count'];
            } elseif ($row['status'] === 'completed') {
                $counselling_stats['completed'] += $row['count'];
            }
        }
        
        $data = [
            "report_type" => "Course Summary Report",
            "course" => $course,
            "risk_summary" => $risk_summary,
            "total_students" => array_sum($risk_summary),
            "average_attendance" => round($averages['avg_attendance'] ?? 0, 2),
            "average_marks" => round($averages['avg_marks'] ?? 0, 2),
            "counselling_stats" => $counselling_stats,
            "generated_at" => date('Y-m-d H:i:s')
        ];
        
        if ($format === 'csv') {
            outputCSV("course_summary_$course_id.csv", [
                ['Metric', 'Value'],
                ['Course Code', $course['course_code']],
                ['Course Name', $course['course_name']],
                ['Total Students', array_sum($risk_summary)],
                ['High Risk', $risk_summary['HIGH']],
                ['Medium Risk', $risk_summary['MEDIUM']],
                ['Low Risk', $risk_summary['LOW']],
                ['Safe', $risk_summary['SAFE']],
                ['Average Attendance', round($averages['avg_attendance'] ?? 0, 2) . '%'],
                ['Average Marks', round($averages['avg_marks'] ?? 0, 2)],
                ['Counselling Pending', $counselling_stats['pending']],
                ['Counselling Completed', $counselling_stats['completed']],
                ['Generated At', date('Y-m-d H:i:s')]
            ]);
        }
        
        sendResponse("success", $data);
        break;
        
    case 'at_risk':
        if (empty($course_id)) {
            sendResponse("error", null, "Course ID is required");
        }
        
        // Get high and medium risk students
        $stmt = $conn->prepare("
            SELECT 
                s.reg_no, s.name, s.department, s.email, s.phone,
                ar.attendance, ar.marks, ar.attempts,
                rs.risk_level, rs.risk_score,
                u.name as mentor_name,
                cs.status as counselling_status
            FROM students s
            JOIN course_students cst ON s.student_id = cst.student_id
            LEFT JOIN academic_records ar ON s.student_id = ar.student_id AND ar.course_id = ?
            
            -- FIX: Join only LATEST risk status
            LEFT JOIN risk_status rs ON s.student_id = rs.student_id AND rs.course_id = ?
                AND rs.risk_id = (
                    SELECT MAX(risk_id) FROM risk_status rs2 
                    WHERE rs2.student_id = rs.student_id AND rs2.course_id = rs.course_id
                )
                
            LEFT JOIN users u ON s.mentor_id = u.user_id
            LEFT JOIN counselling_sessions cs ON s.student_id = cs.student_id
            WHERE cst.course_id = ? AND rs.risk_level IN ('HIGH', 'MEDIUM', 'LOW')
            ORDER BY FIELD(rs.risk_level, 'HIGH', 'MEDIUM', 'LOW'), rs.risk_score DESC
        ");
        $stmt->bind_param("iii", $course_id, $course_id, $course_id);
        $stmt->execute();
        $students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
        
        if ($format === 'csv') {
            $csvData = [['Reg No', 'Name', 'Department', 'Risk Level', 'Risk Score', 'Attendance', 'Marks', 'Mentor', 'Counselling Status']];
            foreach ($students as $s) {
                $csvData[] = [
                    $s['reg_no'], $s['name'], $s['department'],
                    $s['risk_level'], $s['risk_score'],
                    $s['attendance'] . '%', $s['marks'],
                    $s['mentor_name'] ?? 'Not Assigned',
                    $s['counselling_status'] ?? 'None'
                ];
            }
            outputCSV("at_risk_students_$course_id.csv", $csvData);
        }
        
        sendResponse("success", [
            "report_type" => "At-Risk Students Report",
            "students" => $students,
            "total_at_risk" => count($students),
            "generated_at" => date('Y-m-d H:i:s')
        ]);
        break;
        
    case 'counselling':
        if (empty($course_id) && empty($user_id)) {
            sendResponse("error", null, "Course ID or User ID is required");
        }
        
        $whereClause = "";
        $params = [];
        $types = "";
        
        if (!empty($course_id)) {
            $whereClause = "cst.course_id = ?";
            $params[] = $course_id;
            $types = "i";
        } else {
            $whereClause = "cs.mentor_id = ?";
            $params[] = $user_id;
            $types = "i";
        }
        
        $query = "
            SELECT 
                s.reg_no, s.name as student_name, s.department,
                u.name as mentor_name,
                cs.status, cs.scheduled_date, cs.scheduled_time, cs.mode,
                cs.request_reason, cs.notes, cs.created_at
            FROM counselling_sessions cs
            JOIN students s ON cs.student_id = s.student_id
            LEFT JOIN course_students cst ON s.student_id = cst.student_id
            LEFT JOIN users u ON cs.mentor_id = u.user_id
            WHERE $whereClause
            ORDER BY cs.created_at DESC
        ";
        
        $stmt = $conn->prepare($query);
        $stmt->bind_param($types, ...$params);
        $stmt->execute();
        $sessions = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
        
        // Count by status
        $status_summary = ['requested' => 0, 'pending' => 0, 'scheduled' => 0, 'completed' => 0, 'rejected' => 0];
        foreach ($sessions as $session) {
            $status = $session['status'];
            if (isset($status_summary[$status])) {
                $status_summary[$status]++;
            }
        }
        
        if ($format === 'csv') {
            $csvData = [['Student Reg No', 'Student Name', 'Department', 'Mentor', 'Status', 'Scheduled Date', 'Scheduled Time', 'Mode', 'Notes']];
            foreach ($sessions as $s) {
                $csvData[] = [
                    $s['reg_no'], $s['student_name'], $s['department'],
                    $s['mentor_name'] ?? 'Not Assigned',
                    $s['status'], $s['scheduled_date'] ?? '', $s['scheduled_time'] ?? '',
                    $s['mode'] ?? '', $s['notes'] ?? ''
                ];
            }
            $filename = !empty($course_id) ? "counselling_course_$course_id.csv" : "counselling_mentor_$user_id.csv";
            outputCSV($filename, $csvData);
        }
        
        sendResponse("success", [
            "report_type" => "Counselling Status Report",
            "status_summary" => $status_summary,
            "sessions" => $sessions,
            "total" => count($sessions),
            "generated_at" => date('Y-m-d H:i:s')
        ]);
        break;
        
    default:
        sendResponse("error", null, "Invalid report type. Valid types: course_summary, at_risk, counselling");
}

/**
 * Output CSV file for download
 */
function outputCSV($filename, $data) {
    header('Content-Type: text/csv');
    header('Content-Disposition: attachment; filename="' . $filename . '"');
    header('Pragma: no-cache');
    header('Expires: 0');
    
    $output = fopen('php://output', 'w');
    foreach ($data as $row) {
        fputcsv($output, $row);
    }
    fclose($output);
    exit;
}
?>
