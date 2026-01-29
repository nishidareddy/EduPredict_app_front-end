<?php
/**
 * EduPredict - Database Configuration
 * Copy this file to: C:\xampp\htdocs\edupredict_backend\config.php
 */

define("DB_HOST", "localhost");
define("DB_USER", "root");
define("DB_PASS", "");
define("DB_NAME", "edupredict");

// Mail configuration (SMTP) - PHPMailer
define('SMTP_HOST', 'smtp.gmail.com');
define('SMTP_PORT', 587);
define('SMTP_USER', 'edupredict.alerts@gmail.com');
define('SMTP_PASS', 'qreo ldfe naen losy');
define('FROM_NAME', 'Student Support System');

// API Base URL (update for production)
define("BASE_URL", "http://10.101.70.169/edupredict_backend/");

// Enable CORS for Android app
header("Access-Control-Allow-Origin: *");
header("Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS");
header("Access-Control-Allow-Headers: Content-Type, Authorization");
header("Content-Type: application/json; charset=UTF-8");

// Handle preflight OPTIONS request
if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(200);
    exit();
}
?>
