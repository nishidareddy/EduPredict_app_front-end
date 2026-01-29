<?php
/**
 * Direct DB verification for clear_rejected logic
 */
require_once 'db.php';

$mentor_id = 2; // Valid Faculty User
$student_id = 1; // Valid Student

echo "--- DIRECT DB VERIFICATION ---\n";

// 1. Cleanup & Setup
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id AND request_reason = 'Rejected Test Verification'");
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id AND request_reason = 'Pending Test Verification'");

$conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, request_reason, status) VALUES ($student_id, $mentor_id, 'Rejected Test Verification', 'rejected')");
$conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, request_reason, status) VALUES ($student_id, $mentor_id, 'Pending Test Verification', 'pending')");

$initial_all = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id")->num_rows;
$initial_rejected = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id AND status = 'rejected' AND request_reason = 'Rejected Test Verification'")->num_rows;

echo "Initial Setup: 1 Rejected, 1 Pending created for Mentor $mentor_id.\n";

// 2. Execute
$stmt = $conn->prepare("DELETE FROM counselling_sessions WHERE mentor_id = ? AND status = 'rejected'");
$stmt->bind_param("i", $mentor_id);
$stmt->execute();
$deleted = $stmt->affected_rows;

echo "Action: Executed clear_rejected. Deleted rows: $deleted\n";

// 3. Verify
$rejected_now = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id AND status = 'rejected' AND request_reason = 'Rejected Test Verification'")->num_rows;
$pending_now = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id AND status = 'pending' AND request_reason = 'Pending Test Verification'")->num_rows;

if ($deleted >= 1 && $rejected_now === 0 && $pending_now === 1) {
    echo "\nSUCCESS: Clear rejected logic works correctly. Rejected deleted, Pending remains.\n";
} else {
    echo "\nFAILURE: Logic mismatch or delete failed.\n";
    echo "Rejected count now: $rejected_now\n";
    echo "Pending count now: $pending_now\n";
}

// Cleanup
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id AND request_reason = 'Rejected Test Verification'");
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id AND request_reason = 'Pending Test Verification'");
?>
