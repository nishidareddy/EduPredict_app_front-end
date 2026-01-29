<?php
/**
 * EduPredict - Delete Counselling Sessions API
 * Deletes specified counselling sessions by ID
 * 
 * POST /delete_counselling.php
 * Body: session_ids (comma-separated)
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$session_ids = getPostData('session_ids');

if (empty($session_ids)) {
    sendResponse("error", null, "Session IDs are required");
}

// Sanitize the IDs
$ids = array_map('intval', explode(",", $session_ids));
$ids = array_filter($ids, function($id) { return $id > 0; });

if (empty($ids)) {
    sendResponse("error", null, "No valid session IDs provided");
}

$idsStr = implode(",", $ids);

// Hide the sessions for faculty (don't delete physically)
$deleteQuery = "UPDATE counselling_sessions SET faculty_cleared = 1 WHERE session_id IN ($idsStr)";
$conn->query($deleteQuery);

$deleted = $conn->affected_rows;

sendResponse("success", ["deleted" => $deleted], "$deleted sessions deleted");
?>
