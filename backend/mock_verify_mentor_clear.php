<?php
/**
 * Mock verification script for clear_rejected
 */
require_once 'db.php';

// Mock getPostData function if it's not defined or defined elsewhere
if (!function_exists('getPostData')) {
    function getPostData($key, $default = null) {
        return $_POST[$key] ?? $default;
    }
}

// Mock sendResponse to just echo and exit
if (!function_exists('sendResponse')) {
    function sendResponse($status, $data, $message) {
        echo json_encode(["status" => $status, "data" => $data, "message" => $message]);
        exit;
    }
}

$mentor_id = 888;
$student_id = 1;

echo "--- MENTOR CLEAR REJECTED MOCK VERIFICATION ---\n";

// 1. Setup
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id");
$conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, request_reason, status) VALUES ($student_id, $mentor_id, 'Mock Rejection', 'rejected')");

echo "Step 1: Created rejected session.\n";

// 2. Execute by including the file
echo "Step 2: Executing clear_rejected logic...\n";
$_SERVER['REQUEST_METHOD'] = 'POST';
$_POST['action'] = 'clear_rejected';
$_POST['mentor_id'] = $mentor_id;

// We need to bypass the 'require_once db.php' in counselling.php if it's already included
// But since it's require_once, it's fine.
include 'counselling.php';

// The script will call sendResponse and exit, which is fine for CLI
?>
