<?php
require_once 'db.php';

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 24;

// Get student IDs for this course
$result = $conn->query("SELECT cs.student_id FROM course_students cs WHERE cs.course_id = $course_id");
$student_ids = [];
while ($row = $result->fetch_assoc()) {
    $student_ids[] = $row['student_id'];
}

// Check for duplicates in students table
$ids_str = implode(',', $student_ids);
$result2 = $conn->query("SELECT student_id, reg_no, name, COUNT(*) as cnt FROM students WHERE student_id IN ($ids_str) GROUP BY student_id");
$students_info = $result2->fetch_all(MYSQLI_ASSOC);

// Count all student rows for these IDs
$result3 = $conn->query("SELECT COUNT(*) as total FROM students WHERE student_id IN ($ids_str)");
$total_student_rows = $result3->fetch_assoc();

// Check if same reg_no appears multiple times (different student_ids but same reg_no)
$result4 = $conn->query("SELECT reg_no, COUNT(*) as cnt FROM students WHERE student_id IN ($ids_str) GROUP BY reg_no HAVING cnt > 1");
$duplicate_regnos = $result4->fetch_all(MYSQLI_ASSOC);

$data = [
    'course_id' => $course_id,
    'student_ids_in_course' => count($student_ids),
    'total_student_table_rows' => $total_student_rows['total'],
    'students_with_duplicate_regnos' => $duplicate_regnos,
    'students_detail' => $students_info
];

header('Content-Type: application/json');
echo json_encode($data, JSON_PRETTY_PRINT);
?>
