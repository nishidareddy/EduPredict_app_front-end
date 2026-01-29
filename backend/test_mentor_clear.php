<?php
/**
 * Test script for clear_rejected action in counselling.php
 */
require_once 'db.php';

// 1. Create a dummy rejected session for a mentor
$mentor_id = 1; // Assuming mentor_id 1 exists
$student_id = 1; // Assuming student_id 1 exists

echo "Creating dummy rejected session...\n";
$conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, request_reason, status) VALUES ($student_id, $mentor_id, 'Test Rejection', 'rejected')");
$session_id = $conn->insert_id;
echo "Created session with ID: $session_id\n";

// 2. Call counselling.php with clear_rejected
echo "Calling clear_rejected...\n";
$_POST['action'] = 'clear_rejected';
$_POST['mentor_id'] = $mentor_id;

// We need to simulate the sendResponse/getPostData environment or just hit it via curl
// Since it's local, I'll just run it via command line and mock the post data manually in the script if needed
// Actually, let's just make a separate file that hits the endpoint via curl to be totally realistic.
?>
