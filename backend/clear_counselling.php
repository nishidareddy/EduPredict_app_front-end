<?php
/**
 * EduPredict - Clear Counselling Sessions API
 * Clears all counselling sessions for a course
 * 
 * POST /clear_counselling.php
 * Body: course_id
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = intval(getPostData('course_id'));

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

$type = getPostData('type'); // 'active', 'completed', 'rejected', 'all'

if ($type === 'completed') {
    // Hide completed sessions for faculty (History cleanup)
    $stmt = $conn->prepare("UPDATE counselling_sessions SET faculty_cleared = 1 WHERE course_id = ? AND status = 'completed'");
    $action_text = "completed";
} elseif ($type === 'rejected') {
    // Hide rejected/failed sessions for faculty
    $stmt = $conn->prepare("UPDATE counselling_sessions SET faculty_cleared = 1 WHERE course_id = ? AND status IN ('rejected', 'failed')");
    $action_text = "rejected";
} elseif ($type === 'not_sent') {
    // Hide 'failed' sessions for faculty
    $stmt = $conn->prepare("UPDATE counselling_sessions SET faculty_cleared = 1 WHERE course_id = ? AND status = 'failed'");
    $action_text = "not sent";
} elseif ($type === 'all') {
    // Hide EVERYTHING for faculty
    $stmt = $conn->prepare("UPDATE counselling_sessions SET faculty_cleared = 1 WHERE course_id = ?");
    $action_text = "all";
} else {
    // Default: active (Hide but preserve history)
    $stmt = $conn->prepare("UPDATE counselling_sessions SET faculty_cleared = 1 WHERE course_id = ? AND status NOT IN ('completed', 'rejected', 'failed')");
    $action_text = "active";
}

$stmt->bind_param("i", $course_id);
$stmt->execute();

$deleted = $conn->affected_rows;

// CRITICAL FIX: Reset the cached status in 'risk_status' table
// We use a subquery to see if the student STILL has any other SESSIONS of that type
// if we only delete some. But usually clear means clear all for that course.
if ($type === 'completed') { 
    $conn->query("UPDATE risk_status SET counselling_status = NULL WHERE course_id = $course_id AND UPPER(counselling_status) = 'COMPLETED'");
} elseif ($type === 'rejected') {
    $conn->query("UPDATE risk_status SET counselling_status = NULL WHERE course_id = $course_id AND UPPER(counselling_status) IN ('REJECTED', 'FAILED', 'NOT_SENT')");
} elseif ($type === 'not_sent') {
    // Do nothing to risk_status - only hide from counselling tab
} elseif ($type === 'all') {
    $conn->query("UPDATE risk_status SET counselling_status = NULL WHERE course_id = $course_id");
} else {
    // Active only
    $conn->query("UPDATE risk_status SET counselling_status = NULL WHERE course_id = $course_id AND (counselling_status IS NULL OR UPPER(counselling_status) NOT IN ('COMPLETED', 'REJECTED', 'FAILED'))");
}

sendResponse("success", ["deleted" => $deleted], "$deleted counselling sessions cleared");
?>
