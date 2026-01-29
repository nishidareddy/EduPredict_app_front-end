<?php
/**
 * EduPredict - Cancel Counselling Request API
 * Cancels a 'Sent' counselling request by deleting the session.
 * 
 * POST /cancel_counselling.php
 * Body: student_id
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$student_id = intval(getPostData('student_id'));
$faculty_id = intval(getPostData('faculty_id')); // Optional security check

if (empty($student_id)) {
    sendResponse("error", null, "Student ID is required");
}

// Verify current status is 'requested' (Sent)
$check = $conn->prepare("SELECT status FROM counselling_sessions WHERE student_id = ? AND status = 'requested'");
$check->bind_param("i", $student_id);
$check->execute();
$res = $check->get_result();

if ($res->num_rows === 0) {
    sendResponse("error", null, "No active 'Sent' request found for this student");
}

// Delete the session to revert to 'Not Sent'
$stmt = $conn->prepare("DELETE FROM counselling_sessions WHERE student_id = ? AND status = 'requested'");
$stmt->bind_param("i", $student_id);

if ($stmt->execute()) {
    sendResponse("success", null, "Counselling request cancelled");
} else {
    sendResponse("error", null, "Failed to cancel request: " . $conn->error);
}
?>
