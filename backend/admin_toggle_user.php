<?php
/**
 * EduPredict - Toggle User Status API (Admin)
 * Enables/disables user account
 * 
 * POST /admin_toggle_user.php
 * Body: { user_id }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$user_id = getPostData('user_id');

if (empty($user_id)) {
    sendResponse("error", null, "User ID is required");
}

// Toggle status
$stmt = $conn->prepare("UPDATE users SET status = IF(status = 'active', 'inactive', 'active') WHERE user_id = ?");
$stmt->bind_param("i", $user_id);

if ($stmt->execute() && $stmt->affected_rows > 0) {
    // Get new status
    $result = $conn->query("SELECT status FROM users WHERE user_id = $user_id");
    $new_status = $result->fetch_assoc()['status'];
    sendResponse("success", ["new_status" => $new_status], "User status updated");
} else {
    sendResponse("error", null, "Failed to update user status");
}
?>
