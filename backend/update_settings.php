<?php
/**
 * EduPredict - Update Settings API
 * Update user profile settings
 * 
 * POST /update_settings.php
 * Body: { user_id, setting_key, setting_value }
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$user_id = getPostData('user_id');
$key = getPostData('key');
$value = getPostData('value');

if (empty($user_id) || empty($key)) {
    sendResponse("error", null, "User ID and Setting Key are required");
}

// Validate Allowed Keys
$allowed_keys = ['auto_counselling', 'auto_parent_notification', 'phone', 'email'];
if (!in_array($key, $allowed_keys)) {
    sendResponse("error", null, "Invalid setting key: $key");
}

// Prepare value
if ($key === 'auto_counselling' || $key === 'auto_parent_notification') {
    $value = $value === 'true' || $value === '1' || $value === true ? 1 : 0;
    $query = "UPDATE users SET $key = ? WHERE user_id = ?";
    $stmt = $conn->prepare($query);
    $stmt->bind_param("ii", $value, $user_id);
} else {
    $query = "UPDATE users SET $key = ? WHERE user_id = ?";
    $stmt = $conn->prepare($query);
    $stmt->bind_param("si", $value, $user_id);
}

if ($stmt->execute()) {
    if ($stmt->affected_rows > 0 || $stmt->errno == 0) {
        sendResponse("success", ['key' => $key, 'value' => $value], "Settings updated updated successfully");
    } else {
        sendResponse("error", null, "No changes made");
    }
} else {
    sendResponse("error", null, "Failed to update settings: " . $stmt->error);
}
?>
