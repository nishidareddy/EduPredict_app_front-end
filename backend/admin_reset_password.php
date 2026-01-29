<?php
/**
 * EduPredict - Reset Password API (Admin)
 * Resets user password to temporary password
 * 
 * POST /admin_reset_password.php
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

// Generate temporary password
$temp_password = "Temp@" . rand(1000, 9999);
$hashed_password = password_hash($temp_password, PASSWORD_DEFAULT);

// Update password and force change on next login
$stmt = $conn->prepare("UPDATE users SET password = ?, force_password_change = TRUE WHERE user_id = ?");
$stmt->bind_param("si", $hashed_password, $user_id);

if ($stmt->execute() && $stmt->affected_rows > 0) {
    sendResponse("success", ["temp_password" => $temp_password], "Password reset successfully. Temporary password: $temp_password");
} else {
    sendResponse("error", null, "Failed to reset password");
}
?>
