<?php
// Simulate User Request for Course 13
$_SERVER['REQUEST_METHOD'] = 'POST';
require_once 'db.php';

$course_id = 13;
$faculty_id = 6;
$student_ids = "152,153,154,155,156,157,158,159,160,161,165,166,587,588,589,590,591,622,623,624";

$_POST['course_id'] = $course_id;
$_POST['faculty_id'] = $faculty_id;
$_POST['student_ids'] = $student_ids;
$_POST['action'] = "send_all_counselling";

echo "Simulating Batch Action for Course $course_id with 20 students...\n";

ob_start();
include 'batch_student_actions.php';
$out = ob_get_clean();

echo "API Response:\n$out\n";

$json = json_decode($out, true);
if ($json && isset($json['data']['details'])) {
    echo "\nFailure Details:\n";
    foreach($json['data']['details'] as $detail) {
        echo "- $detail\n";
    }
}
?>
