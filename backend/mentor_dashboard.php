<?php
/**
 * EduPredict - Mentor Dashboard API
 * Returns dashboard statistics for mentor
 * 
 * GET /mentor_dashboard.php?user_id=X
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method");
}

$user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;

if (empty($user_id)) {
    sendResponse("error", null, "User ID is required");
}

$data = [];

// Get user info
$stmt = $conn->prepare("SELECT name FROM users WHERE user_id = ?");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$user = $stmt->get_result()->fetch_assoc();
$data['user_name'] = $user['name'];

// Total mentees
$stmt = $conn->prepare("SELECT COUNT(*) as count FROM students WHERE mentor_id = ?");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$data['total_mentees'] = $stmt->get_result()->fetch_assoc()['count'];

// New counselling requests
$stmt = $conn->prepare("SELECT COUNT(*) as count FROM counselling_sessions WHERE mentor_id = ? AND status = 'requested'");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$data['new_requests'] = $stmt->get_result()->fetch_assoc()['count'];

// Pending counselling
$stmt = $conn->prepare("SELECT COUNT(*) as count FROM counselling_sessions WHERE mentor_id = ? AND status = 'pending'");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$data['pending_counselling'] = $stmt->get_result()->fetch_assoc()['count'];

// Completed counselling
$stmt = $conn->prepare("SELECT COUNT(*) as count FROM counselling_sessions WHERE mentor_id = ? AND status = 'completed'");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$data['completed_counselling'] = $stmt->get_result()->fetch_assoc()['count'];

// High risk mentees count
$stmt = $conn->prepare("
    SELECT COUNT(DISTINCT s.student_id) as count 
    FROM students s
    JOIN risk_status rs ON s.student_id = rs.student_id
    WHERE s.mentor_id = ? AND rs.risk_level = 'HIGH'
");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$data['high_risk_mentees'] = $stmt->get_result()->fetch_assoc()['count'];

sendResponse("success", $data);
?>
