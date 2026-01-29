<?php
/**
 * EduPredict - Admin Dashboard API
 * Returns dashboard statistics for admin
 * 
 * GET /admin_dashboard.php
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$data = [];

// Total admins
$result = $conn->query("SELECT COUNT(*) as count FROM users WHERE role = 'admin'");
$data['total_admins'] = $result->fetch_assoc()['count'];

// Total faculty
$result = $conn->query("SELECT COUNT(*) as count FROM users WHERE role = 'faculty'");
$data['total_faculty'] = $result->fetch_assoc()['count'];

// Active accounts
$result = $conn->query("SELECT COUNT(*) as count FROM users WHERE status = 'active'");
$data['active_accounts'] = $result->fetch_assoc()['count'];

// Inactive accounts
$result = $conn->query("SELECT COUNT(*) as count FROM users WHERE status = 'inactive'");
$data['inactive_accounts'] = $result->fetch_assoc()['count'];

sendResponse("success", $data);
?>
