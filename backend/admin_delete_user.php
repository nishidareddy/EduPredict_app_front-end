<?php
/**
 * EduPredict - Delete User API (Admin)
 * Permanently deletes a user from the database
 * 
 * POST /admin_delete_user.php
 * Body: { user_id }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$user_id = getPostData('user_id');

// Validation
if (empty($user_id)) {
    sendResponse("error", null, "User ID is required");
}

// Check if user exists
$stmt = $conn->prepare("SELECT user_id, name, role FROM users WHERE user_id = ?");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows === 0) {
    sendResponse("error", null, "User not found");
}

$user = $result->fetch_assoc();

// Prevent deleting the last admin
if ($user['role'] === 'admin') {
    $adminCount = $conn->query("SELECT COUNT(*) as count FROM users WHERE role = 'admin'")->fetch_assoc()['count'];
    if ($adminCount <= 1) {
        sendResponse("error", null, "Cannot delete the last admin user");
    }
}

// Delete user
$stmt = $conn->prepare("DELETE FROM users WHERE user_id = ?");
$stmt->bind_param("i", $user_id);

if ($stmt->execute()) {
    sendResponse("success", [
        "deleted_user_id" => $user_id,
        "deleted_user_name" => $user['name']
    ], "User deleted successfully");
} else {
    sendResponse("error", null, "Failed to delete user: " . $conn->error);
}
?>
