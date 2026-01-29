<?php
/**
 * Verification script for clear_rejected action in counselling.php
 */
require_once 'db.php';

// Prepare data
$mentor_id = 999; 
$student_id = 1;

echo "--- MENTOR CLEAR REJECTED VERIFICATION ---\n";

// 1. Setup: Create a rejected session for dummy mentor 999
echo "Step 1: Creating rejected session for mentor $mentor_id...\n";
$conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, request_reason, status) VALUES ($student_id, $mentor_id, 'Verification Test', 'rejected')");
$check = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id AND status = 'rejected'");
if ($check->num_rows > 0) {
    echo "SUCCESS: Rejected session created.\n";
} else {
    die("FAILURE: Could not create rejected session.\n");
}

// 2. Execute: Trigger clear_rejected via CURL to simulate real API call
echo "\nStep 2: Triggering clear_rejected API...\n";
$url = "http://localhost/edupredict_backend/counselling.php";
$postData = [
    'action' => 'clear_rejected',
    'mentor_id' => $mentor_id
];

$ch = curl_init($url);
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
curl_setopt($ch, CURLOPT_POSTFIELDS, http_build_query($postData));
$response = curl_exec($ch);
curl_close($ch);

echo "API Response: $response\n";

// 3. Verify: Check if session still exists
echo "\nStep 3: Verifying session deletion...\n";
$checkMatch = $conn->query("SELECT * FROM counselling_sessions WHERE mentor_id = $mentor_id AND status = 'rejected'");
if ($checkMatch->num_rows === 0) {
    echo "SUCCESS: API successfully deleted the rejected session.\n";
} else {
    echo "FAILURE: Session still exists.\n";
}

// Cleanup
$conn->query("DELETE FROM counselling_sessions WHERE mentor_id = $mentor_id");
echo "\n--- VERIFICATION COMPLETE ---\n";
?>
