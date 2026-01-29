<?php
/**
 * EduPredict - Login API
 * Handles authentication for all roles
 * 
 * POST /login.php
 * Body: { "email": "...", "password": "..." } or { "reg_id": "...", "password": "..." }
 * 
 * Response:
 * Success: { "status": "success", "user": {...}, "role": "admin|faculty" }
 * Error: { "status": "error", "message": "..." }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

// Get credentials (support both email and reg_id login)
$email = getPostData('email');
$reg_id = getPostData('reg_id');
$password = getPostData('password');

if (empty($password)) {
    sendResponse("error", null, "Password is required");
}

if (empty($email) && empty($reg_id)) {
    sendResponse("error", null, "Email or Registration ID is required");
}

// Build query based on login type
if (!empty($email)) {
    $stmt = $conn->prepare("SELECT * FROM users WHERE email = ? AND status = 'active'");
    $stmt->bind_param("s", $email);
} else {
    $stmt = $conn->prepare("SELECT * FROM users WHERE reg_id = ? AND status = 'active'");
    $stmt->bind_param("s", $reg_id);
}

$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows === 0) {
    sendResponse("error", null, "User not found or account is inactive");
}

$user = $result->fetch_assoc();

// Verify password
if (!password_verify($password, $user['password'])) {
    sendResponse("error", null, "Invalid password");
}

// Remove sensitive data before sending
unset($user['password']);

// Add additional info based on role
if ($user['role'] === 'faculty') {
    // Faculty can switch between faculty/mentor modes
    $user['can_switch_role'] = true;
    $user['available_modes'] = ['faculty', 'mentor'];
}

// Check if force password change is required
if ($user['force_password_change']) {
    $user['require_password_change'] = true;
}

// Convert auto_counselling to boolean
$user['auto_counselling'] = isset($user['auto_counselling']) ? (bool)$user['auto_counselling'] : false;

sendResponse("success", ["user" => $user]);
?>
