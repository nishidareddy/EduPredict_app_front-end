<?php
require_once 'db.php';
$res = $conn->query("SELECT course_id, COUNT(*) as cnt FROM course_students GROUP BY course_id HAVING cnt >= 15 ORDER BY cnt DESC LIMIT 1");
$row = $res->fetch_assoc();
if ($row) {
    echo "COURSE_ID: " . $row['course_id'] . " (Students: " . $row['cnt'] . ")\n";
    
    // Get list of student IDs for this course
    $ids_res = $conn->query("SELECT student_id FROM course_students WHERE course_id = " . $row['course_id']);
    $ids = [];
    while($r = $ids_res->fetch_assoc()) $ids[] = $r['student_id'];
    echo "STUDENT_IDS: " . implode(",", $ids) . "\n";
    
    // Get faculty_id
    $fac_res = $conn->query("SELECT faculty_id FROM courses WHERE course_id = " . $row['course_id']);
    $fac = $fac_res->fetch_assoc();
    echo "FACULTY_ID: " . $fac['faculty_id'] . "\n";
} else {
    echo "NONE\n";
}
?>
