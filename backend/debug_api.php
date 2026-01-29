<?php
/**
 * EduPredict - Connectivity Debug API
 * Access this via browser: http://10.101.70.169/edupredict_backend/debug_api.php
 */

require_once 'db.php';

header("Content-Type: application/json");

$debug = [
    "status" => "success",
    "timestamp" => date("Y-m-d H:i:s"),
    "server_info" => [
        "php_version" => PHP_VERSION,
        "server_addr" => $_SERVER['SERVER_ADDR'] ?? 'Unknown',
        "remote_addr" => $_SERVER['REMOTE_ADDR'] ?? 'Unknown',
        "request_method" => $_SERVER['REQUEST_METHOD']
    ],
    "database" => [
        "host" => DB_HOST,
        "name" => DB_NAME,
        "user" => DB_USER,
        "charset" => $conn->character_set_name(),
        "connected" => true
    ],
    "test_queries" => []
];

// Test 1: Count Users
$res = $conn->query("SELECT COUNT(*) as count FROM users");
if ($res) {
    $row = $res->fetch_assoc();
    $debug["test_queries"]["users_count"] = $row['count'];
} else {
    $debug["test_queries"]["users_error"] = $conn->error;
}

// Test 2: Check 'counselling_sessions' columns (Verify Migration)
$res = $conn->query("SHOW COLUMNS FROM counselling_sessions LIKE 'faculty_cleared'");
$debug["migration_check"]["faculty_cleared_exists"] = ($res->num_rows > 0);

$res = $conn->query("SHOW COLUMNS FROM counselling_sessions LIKE 'mentor_cleared'");
$debug["migration_check"]["mentor_cleared_exists"] = ($res->num_rows > 0);

echo json_encode($debug, JSON_PRETTY_PRINT);
?>
