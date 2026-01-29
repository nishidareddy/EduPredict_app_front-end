<?php
require_once 'backend/db.php';

echo "Testing Counselling Logic...\n";

// 1. Check if 'sent_at' exists in risk_status (User reported cleared sessions remaining visible)
// The issue might be that risk_status has 'counselling_status' field which is NOT updated when we delete from counselling_sessions table?
// Wait, 'clear_counselling.php' deletes from 'counselling_sessions'.
// 'faculty_course_students.php' joins 'counselling_sessions'.
// So if the row is gone from 'counselling_sessions', the status should revert to 'NOT_SENT'.

// Let's check a sample student
$course_id = 1; // Assuming course 1 exists
$student_id = 1; // Assuming student 1 exists

// Check current status
$res = $conn->query("SELECT * FROM counselling_sessions WHERE course_id = $course_id");
echo "Current Sessions: " . $res->num_rows . "\n";

// 2. Check Mailer
require_once 'backend/mailer.php';
if (function_exists('sendMentorNotification')) {
    echo "sendMentorNotification exists.\n";
} else {
    echo "sendMentorNotification MISSING!\n";
}

?>
