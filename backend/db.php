<?php
/**
 * EduPredict - Database Connection
 * Copy this file to: C:\xampp\htdocs\edupredict_backend\db.php
 */

// Simple Logger to debug connectivity
$log_file = __DIR__ . '/request_log.txt';
$log_msg = date('[Y-m-d H:i:s] ') . $_SERVER['REMOTE_ADDR'] . ' - ' . $_SERVER['REQUEST_METHOD'] . ' ' . $_SERVER['REQUEST_URI'] . "\n";
file_put_contents($log_file, $log_msg, FILE_APPEND);
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    file_put_contents($log_file, "POST Data: " . json_encode($_POST) . "\n", FILE_APPEND);
    file_put_contents($log_file, "PHP Input: " . file_get_contents('php://input') . "\n", FILE_APPEND);
}

require_once 'config.php';

$conn = new mysqli(DB_HOST, DB_USER, DB_PASS, DB_NAME);

if ($conn->connect_error) {
    http_response_code(500);
    echo json_encode([
        "status" => "error",
        "message" => "Database connection failed: " . $conn->connect_error
    ]);
    exit();
}

// Set charset to UTF-8
$conn->set_charset("utf8mb4");

/**
 * Helper function to send JSON response
 */
function sendResponse($status, $data = null, $message = null) {
    if (ob_get_length()) ob_clean();
    header('Content-Type: application/json');
    $response = ["status" => $status];
    if ($message) $response["message"] = $message;
    if ($data) $response["data"] = $data;
    echo json_encode($response);
    exit();
}

/**
 * Helper function to get POST data (supports both form-data and JSON)
 */
function getPostData($key, $default = null) {
    if (isset($_POST[$key])) {
        return trim($_POST[$key]);
    }
    
    // Check for JSON input
    $json = file_get_contents('php://input');
    $data = json_decode($json, true);
    
    if (isset($data[$key])) {
        return trim($data[$key]);
    }
    
    return $default;
}

/**
 * Helper function to sanitize input
 */
function sanitize($conn, $input) {
    return $conn->real_escape_string(trim($input));
}
?>
