<?php
/**
 * EduPredict - Change Password API
 * Updates user password
 * 
 * POST /change_password.php
 * Body: { user_id, current_password, new_password }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$user_id = getPostData('user_id');
$current_password = getPostData('current_password');
$new_password = getPostData('new_password');

if (empty($user_id) || empty($current_password) || empty($new_password)) {
    sendResponse("error", null, "All fields are required");
}

// Validate new password strength
if (strlen($new_password) < 6) {
    sendResponse("error", null, "Password must be at least 6 characters");
}

// Verify current password
$stmt = $conn->prepare("SELECT password FROM users WHERE user_id = ?");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows === 0) {
    sendResponse("error", null, "User not found");
}

$user = $result->fetch_assoc();

if (!password_verify($current_password, $user['password'])) {
    sendResponse("error", null, "Current password is incorrect");
}

// Update password
$hashed_password = password_hash($new_password, PASSWORD_DEFAULT);
$stmt = $conn->prepare("UPDATE users SET password = ?, force_password_change = FALSE WHERE user_id = ?");
$stmt->bind_param("si", $hashed_password, $user_id);

if ($stmt->execute()) {
    sendResponse("success", null, "Password changed successfully");
} else {
    sendResponse("error", null, "Failed to change password");
}
?>
