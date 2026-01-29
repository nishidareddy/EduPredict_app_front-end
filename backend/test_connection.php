<?php
// test_connection.php
header("Access-Control-Allow-Origin: *");
header("Content-Type: application/json");

echo json_encode([
    "status" => "success",
    "message" => "Connection Successful! Backend is reachable.",
    "server_ip" => $_SERVER['SERVER_ADDR'],
    "client_ip" => $_SERVER['REMOTE_ADDR'],
    "timestamp" => date("Y-m-d H:i:s")
]);
?>
