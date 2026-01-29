<?php
/**
 * EduPredict - Add User API (Admin)
 * Creates new admin or faculty user
 * 
 * POST /admin_add_user.php
 * Body: { reg_id, name, email, password, role, status }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$reg_id = getPostData('reg_id');
$name = getPostData('name');
$email = getPostData('email');
$password = getPostData('password');
$role = getPostData('role', 'faculty');
$status = getPostData('status', 'active');

// Validation
if (empty($reg_id) || empty($name) || empty($email) || empty($password)) {
    sendResponse("error", null, "All fields are required");
}

if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    sendResponse("error", null, "Invalid email format");
}

if (!in_array($role, ['admin', 'faculty'])) {
    sendResponse("error", null, "Invalid role. Must be 'admin' or 'faculty'");
}

// Check if user already exists
$stmt = $conn->prepare("SELECT user_id FROM users WHERE email = ? OR reg_id = ?");
$stmt->bind_param("ss", $email, $reg_id);
$stmt->execute();
if ($stmt->get_result()->num_rows > 0) {
    sendResponse("error", null, "User with this email or registration ID already exists");
}

// Hash password
$hashed_password = password_hash($password, PASSWORD_DEFAULT);

// Insert user
$stmt = $conn->prepare("INSERT INTO users (reg_id, name, email, password, role, status, force_password_change) VALUES (?, ?, ?, ?, ?, ?, TRUE)");
$stmt->bind_param("ssssss", $reg_id, $name, $email, $hashed_password, $role, $status);

if ($stmt->execute()) {
    $user_id = $conn->insert_id;
    sendResponse("success", ["user_id" => $user_id], "User created successfully");
} else {
    sendResponse("error", null, "Failed to create user: " . $conn->error);
}
?>
