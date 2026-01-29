<?php
/**
 * Create Student Groups API - BALANCED AI GROUPING
 * Creates balanced groups with mixed performance levels
 * 
 * Algorithm:
 * 1. Calculate performance score for each student
 * 2. Sort students by performance (best to worst)
 * 3. Distribute using round-robin to ensure balance
 * 4. Each group gets mix of top, average, and low performers
 */

header('Content-Type: application/json');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: POST');

require_once 'db.php';

// Get request data
$course_id = isset($_POST['course_id']) ? intval($_POST['course_id']) : 0;
$groups_count = isset($_POST['groups_count']) ? intval($_POST['groups_count']) : 3;
$grouping_mode = isset($_POST['grouping_mode']) ? $_POST['grouping_mode'] : 'balanced';

if ($course_id <= 0) {
    echo json_encode(['status' => 'error', 'message' => 'Invalid course_id']);
    exit;
}

// Get faculty_id (created_by) from course
$facStmt = $conn->prepare("SELECT faculty_id FROM courses WHERE course_id = ?");
$facStmt->bind_param("i", $course_id);
$facStmt->execute();
$facResult = $facStmt->get_result();
if ($facResult->num_rows == 0) {
    echo json_encode(['status' => 'error', 'message' => 'Course not found']);
    exit;
}
$user_id = $facResult->fetch_assoc()['faculty_id'];

if ($groups_count < 2 || $groups_count > 10) {
    echo json_encode(['status' => 'error', 'message' => 'Groups count must be between 2 and 10']);
    exit;
}

// Delete existing groups for this course
$stmt = $conn->prepare("DELETE FROM student_groups WHERE course_id = ?");
$stmt->bind_param("i", $course_id);
$stmt->execute();

// Fetch students with their performance data (STRICT: Unique students only)
$query = "
    SELECT DISTINCT
        s.student_id,
        s.reg_no,
        s.name,
        COALESCE(ar.attendance, 0) as attendance,
        COALESCE(ar.marks, 0) as marks,
        COALESCE(rs.risk_level, 'SAFE') as risk_level
    FROM students s
    JOIN course_students cs ON s.student_id = cs.student_id
    LEFT JOIN academic_records ar ON s.student_id = ar.student_id AND ar.course_id = ?
    LEFT JOIN (
        SELECT student_id, course_id, risk_level
        FROM risk_status rs1
        WHERE risk_id = (SELECT MAX(risk_id) FROM risk_status rs2 WHERE rs2.student_id = rs1.student_id AND rs2.course_id = rs1.course_id)
    ) rs ON s.student_id = rs.student_id AND rs.course_id = ?
    WHERE cs.course_id = ?
";

$stmt = $conn->prepare($query);
$stmt->bind_param("iii", $course_id, $course_id, $course_id);
$stmt->execute();
$result = $stmt->get_result();

$students = [];
while ($row = $result->fetch_assoc()) {
    // Calculate performance score (higher = better performance)
    // Based on grouping mode
    switch ($grouping_mode) {
        case 'performance':
            $score = $row['marks']; // 0-100 scale
            break;
        case 'attendance':
            $score = $row['attendance']; // 0-100 scale
            break;
        case 'balanced':
        default:
            // Weighted combination: 50% marks + 50% attendance
            $score = ($row['marks'] * 0.5) + ($row['attendance'] * 0.5);
            break;
    }
    
    $students[] = [
        'student_id' => $row['student_id'],
        'reg_no' => $row['reg_no'],
        'name' => $row['name'],
        'attendance' => floatval($row['attendance']),
        'marks' => floatval($row['marks']),
        'risk_level' => $row['risk_level'],
        'performance_score' => round($score, 2)
    ];
}

$totalStudents = count($students);

if ($totalStudents < $groups_count) {
    echo json_encode(['status' => 'error', 'message' => 'Not enough students to create ' . $groups_count . ' groups. You have ' . $totalStudents . ' students.']);
    exit;
}

// ==========================================
// BALANCED GROUPING ALGORITHM
// ==========================================

// Step 1: Sort students by performance score (HIGHEST to LOWEST)
usort($students, function($a, $b) {
    return $b['performance_score'] <=> $a['performance_score'];
});

// Step 2: Initialize groups
$groups = [];
$groupNames = ['Group A', 'Group B', 'Group C', 'Group D', 'Group E', 
               'Group F', 'Group G', 'Group H', 'Group I', 'Group J'];

for ($i = 0; $i < $groups_count; $i++) {
    $groups[$i] = [
        'name' => $groupNames[$i],
        'students' => [],
        'total_score' => 0
    ];
}

// Step 3: Round-robin distribution for balanced groups
// Alternate direction each round to ensure even distribution
$direction = 1; // 1 = forward, -1 = backward
$groupIndex = 0;

foreach ($students as $student) {
    // Add student to current group
    $groups[$groupIndex]['students'][] = $student;
    $groups[$groupIndex]['total_score'] += $student['performance_score'];
    
    // Move to next group
    $groupIndex += $direction;
    
    // Change direction at boundaries (snake/zigzag pattern)
    if ($groupIndex >= $groups_count) {
        $groupIndex = $groups_count - 1;
        $direction = -1;
    } else if ($groupIndex < 0) {
        $groupIndex = 0;
        $direction = 1;
    }
}

// Step 4: Save groups to database and prepare response
$createdGroups = [];

foreach ($groups as $index => $group) {
    $studentCount = count($group['students']);
    if ($studentCount == 0) continue;
    
    $avgScore = $group['total_score'] / $studentCount;
    $groupName = $group['name'];
    
    // Insert group into database
    $stmt = $conn->prepare("INSERT INTO student_groups (course_id, group_name, group_mode, avg_risk_score, created_by) VALUES (?, ?, ?, ?, ?)");
    $stmt->bind_param("issdi", $course_id, $groupName, $grouping_mode, $avgScore, $user_id);
    $stmt->execute();
    $group_id = $conn->insert_id;
    
    // Insert group members
    $groupMembers = [];
    foreach ($group['students'] as $student) {
        $stmt2 = $conn->prepare("INSERT INTO student_group_members (group_id, student_id) VALUES (?, ?)");
        $stmt2->bind_param("ii", $group_id, $student['student_id']);
        $stmt2->execute();
        
        $groupMembers[] = [
            'student_id' => $student['student_id'],
            'reg_no' => $student['reg_no'],
            'name' => $student['name'],
            'risk_level' => $student['risk_level'],
            'performance_score' => $student['performance_score']
        ];
    }
    
    $createdGroups[] = [
        'group_id' => $group_id,
        'group_name' => $groupName,
        'avg_performance_score' => round($avgScore, 1),
        'student_count' => $studentCount,
        'students' => $groupMembers
    ];
}

echo json_encode([
    'status' => 'success',
    'message' => 'Balanced groups created successfully',
    'total_students' => $totalStudents,
    'groups_count' => count($createdGroups),
    'grouping_mode' => $grouping_mode,
    'groups' => $createdGroups
]);

$conn->close();
?>
