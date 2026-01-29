<?php
/**
 * Get Student Groups API
 * Returns existing groups for a course with student details
 */

header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST');

require_once 'db.php';

$course_id = isset($_REQUEST['course_id']) ? intval($_REQUEST['course_id']) : 0;

if ($course_id <= 0) {
    echo json_encode(['status' => 'error', 'message' => 'Invalid course_id']);
    exit;
}

// Fetch groups for this course
$query = "
    SELECT 
        sg.id as group_id,
        sg.group_name,
        sg.group_mode,
        sg.avg_risk_score,
        sg.created_at
    FROM student_groups sg
    WHERE sg.course_id = ?
    ORDER BY sg.avg_risk_score DESC
";

$stmt = $conn->prepare($query);
$stmt->bind_param("i", $course_id);
$stmt->execute();
$result = $stmt->get_result();

$groups = [];
while ($row = $result->fetch_assoc()) {
    // Fetch members for this group
    $memberQuery = "
        SELECT 
            s.student_id,
            s.reg_no,
            s.name,
            COALESCE(rs.risk_level, 'SAFE') as risk_level,
            COALESCE(ar.attendance, 0) as attendance,
            COALESCE(ar.marks, 0) as marks
        FROM student_group_members sgm
        JOIN students s ON sgm.student_id = s.student_id
        LEFT JOIN risk_status rs ON s.student_id = rs.student_id AND rs.course_id = ?
        LEFT JOIN academic_records ar ON s.student_id = ar.student_id AND ar.course_id = ?
        WHERE sgm.group_id = ?
        ORDER BY s.name
    ";
    
    $memberStmt = $conn->prepare($memberQuery);
    $memberStmt->bind_param("iii", $course_id, $course_id, $row['group_id']);
    $memberStmt->execute();
    $memberResult = $memberStmt->get_result();
    
    $members = [];
    while ($member = $memberResult->fetch_assoc()) {
        $members[] = [
            'student_id' => $member['student_id'],
            'reg_no' => $member['reg_no'],
            'name' => $member['name'],
            'risk_level' => $member['risk_level'],
            'attendance' => floatval($member['attendance']),
            'marks' => floatval($member['marks'])
        ];
    }
    
    $groups[] = [
        'group_id' => $row['group_id'],
        'group_name' => $row['group_name'],
        'group_mode' => $row['group_mode'],
        'avg_risk_score' => floatval($row['avg_risk_score']),
        'student_count' => count($members),
        'created_at' => $row['created_at'],
        'students' => $members
    ];
}

if (empty($groups)) {
    echo json_encode([
        'status' => 'success',
        'message' => 'No groups found',
        'groups_count' => 0,
        'groups' => []
    ]);
} else {
    echo json_encode([
        'status' => 'success',
        'groups_count' => count($groups),
        'groups' => $groups
    ]);
}

$conn->close();
?>
