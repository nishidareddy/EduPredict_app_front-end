<?php
/**
 * EduPredict - List Users API (Admin)
 * Returns list of users filtered by role
 * 
 * GET /admin_list_users.php?role=faculty|admin|all
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$role = isset($_GET['role']) ? $_GET['role'] : 'all';

$query = "SELECT user_id, reg_id, name, email, role, status, created_at FROM users";

if ($role === 'faculty') {
    $query .= " WHERE role = 'faculty'";
} elseif ($role === 'admin') {
    $query .= " WHERE role = 'admin'";
}

$query .= " ORDER BY created_at DESC";

$result = $conn->query($query);
$users = [];

while ($row = $result->fetch_assoc()) {
    $users[] = $row;
}

sendResponse("success", ["users" => $users, "count" => count($users)]);
?>
