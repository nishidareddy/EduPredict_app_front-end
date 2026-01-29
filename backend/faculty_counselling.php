<?php
/**
 * EduPredict - Faculty Counselling API
 * Get counselling sessions for a course with detailed status
 * 
 * GET /faculty_counselling.php?course_id=X
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

// Get all students in the course with their counselling status
$query = "
    SELECT 
        s.student_id, s.reg_no, s.name as student_name, s.mentor_id,
        u.name as mentor_name, u.reg_id as mentor_reg_id, u.status as mentor_status,
        rs.risk_level, rs.risk_score,
        cs.session_id, cs.status as counselling_status, cs.request_reason,
        cs.scheduled_date, cs.scheduled_time, cs.mode,
        cs.notes, cs.created_at as counselling_created_at, cs.updated_at as counselling_updated_at
    FROM students s
    JOIN course_students cst ON s.student_id = cst.student_id
    LEFT JOIN risk_status rs ON rs.risk_id = (
        SELECT MAX(risk_id) FROM risk_status rs2 
        WHERE rs2.student_id = s.student_id AND rs2.course_id = cst.course_id
    )
    LEFT JOIN users u ON s.mentor_id = u.user_id
    INNER JOIN (
        SELECT cs2.*, csc2.course_id as mapping_course_id
        FROM counselling_sessions cs2
        JOIN counselling_session_courses csc2 ON cs2.session_id = csc2.session_id
        WHERE cs2.faculty_cleared = 0
    ) cs ON s.student_id = cs.student_id AND cs.mapping_course_id = cst.course_id
    WHERE cst.course_id = ?
    ORDER BY 
        CASE rs.risk_level
            WHEN 'HIGH' THEN 1
            WHEN 'MEDIUM' THEN 2
            WHEN 'LOW' THEN 3
            ELSE 4
        END,
        s.name ASC
";

$stmt = $conn->prepare($query);
$stmt->bind_param("i", $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

// Process each student to add display status
$sessions = [];
$stats = ['sent' => 0, 'not_sent' => 0, 'pending' => 0, 'accepted' => 0, 'completed' => 0, 'rejected' => 0];

foreach ($students as $student) {
    $displayStatus = '';
    $statusReason = '';
    $statusColor = '';
    
    $riskLevel = $student['risk_level'] ?? 'SAFE';
    
    // Check counselling status for ALL students (no skip logic)
    $mentorIdExists = !empty($student['mentor_id']);
    $mentorFound = !empty($student['mentor_name']);
    $mentorStatus = $student['mentor_status'] ?? null;
    $hasSession = !empty($student['session_id']);
    
    // Determine display status
    if ($mentorIdExists && !$mentorFound) {
        // Mentor ID exists but not found in users table - failed attempt
        $displayStatus = 'Not Sent';
        $statusReason = 'Invalid Mentor ID: ' . $student['mentor_id'];
        $statusColor = 'red';
        $stats['not_sent']++;
    } elseif ($mentorStatus === 'inactive') {
        // Mentor is inactive - failed attempt
        $displayStatus = 'Not Sent';
        $statusReason = 'Mentor ' . ($student['mentor_reg_id'] ?? $student['mentor_id']) . ' is inactive';
        $statusColor = 'red';
        $stats['not_sent']++;
    } else {
        // Process based on counselling session status
        if (!$hasSession) {
            $displayStatus = 'Not Sent';
            $statusReason = $mentorFound ? 'Pending faculty action' : 'Mentor not assigned';
            $statusColor = 'orange';
            $stats['not_sent']++;
        } else {
            switch ($student['counselling_status']) {
                case 'requested':
                    $displayStatus = 'Sent';
                    $statusReason = 'Waiting for mentor response';
                    $statusColor = 'blue';
                    $stats['sent']++;
                    break;
                case 'pending':
                    $displayStatus = 'Accepted';
                    $statusReason = 'Mentor accepted, awaiting schedule';
                    $statusColor = 'green';
                    $stats['accepted']++;
                    break;
                case 'scheduled':
                    $displayStatus = 'Scheduled';
                    $date = $student['scheduled_date'] ?? '';
                    $time = $student['scheduled_time'] ?? '';
                    $statusReason = 'Date: ' . $date . ', Time: ' . $time;
                    $statusColor = 'green';
                    $stats['accepted']++;
                    break;
                case 'failed':
                    $displayStatus = 'Not Sent';
                    $statusReason = $student['request_reason'] ?? 'System Error';
                    $statusColor = 'red';
                    $stats['not_sent']++;
                    break;
                case 'completed':
                    $displayStatus = 'Completed';
                    $statusReason = 'Counselling session completed';
                    $statusColor = 'green';
                    $stats['completed']++;
                    break;
                case 'rejected':
                    $displayStatus = 'Rejected';
                    $statusReason = $student['notes'] ?? 'Mentor rejected the request';
                    $statusColor = 'red';
                    $stats['rejected']++;
                    break;
                default:
                    $displayStatus = 'Not Sent';
                    $statusReason = 'Unknown status';
                    $statusColor = 'gray';
                    $stats['not_sent']++;
            }
        }
    }
    
    $sessions[] = [
        'student_id' => $student['student_id'],
        'student_name' => $student['student_name'],
        'reg_no' => $student['reg_no'],
        'risk_level' => $riskLevel,
        'mentor_name' => $student['mentor_name'] ?? 'Not Assigned',
        'mentor_reg_id' => $student['mentor_reg_id'] ?? '',
        'display_status' => $displayStatus,
        'status_reason' => $statusReason,
        'status_color' => $statusColor,
        'scheduled_date' => $student['scheduled_date'],
        'scheduled_time' => $student['scheduled_time'],
        'mode' => $student['mode'],
        'notes' => $student['notes'],
        'created_at' => $student['counselling_created_at']
    ];
}

sendResponse("success", [
    "sessions" => $sessions,
    "total" => count($sessions),
    "stats" => $stats
]);
?>
