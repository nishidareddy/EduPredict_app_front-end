<?php
/**
 * repair_db.php
 * Run this script to fix missing tables and columns for multi-course counselling.
 */
require_once 'db.php';

echo "<h2>Database Repair Tool</h2>";

// 1. Ensure auto_counselling column exists in users
$checkColumn = $conn->query("SHOW COLUMNS FROM users LIKE 'auto_counselling'");
if ($checkColumn->num_rows == 0) {
    echo "Adding auto_counselling column to users table... ";
    if ($conn->query("ALTER TABLE users ADD COLUMN auto_counselling BOOLEAN DEFAULT FALSE")) {
        echo "<span style='color:green'>Done</span><br>";
    } else {
        echo "<span style='color:red'>Failed: " . $conn->error . "</span><br>";
    }
} else {
    echo "Column 'auto_counselling' already exists.<br>";
}

// 2. Ensure counselling_session_courses table exists
$checkTable = $conn->query("SHOW TABLES LIKE 'counselling_session_courses'");
if ($checkTable->num_rows == 0) {
    echo "Creating counselling_session_courses table... ";
    $sql = "CREATE TABLE counselling_session_courses (
        id INT AUTO_INCREMENT PRIMARY KEY,
        session_id INT NOT NULL,
        course_id INT NOT NULL,
        risk_level VARCHAR(20),
        request_reason TEXT,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (session_id) REFERENCES counselling_sessions(session_id) ON DELETE CASCADE,
        FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
        UNIQUE KEY unique_session_course (session_id, course_id)
    )";
    if ($conn->query($sql)) {
        echo "<span style='color:green'>Done</span><br>";
    } else {
        echo "<span style='color:red'>Failed: " . $conn->error . "</span><br>";
    }
} else {
    echo "Table 'counselling_session_courses' already exists.<br>";
}

// 3. Migrate any orphaned sessions that don't have a mapping yet
echo "Migrating existing sessions to mapping table... ";
$sql = "INSERT IGNORE INTO counselling_session_courses (session_id, course_id, risk_level, request_reason)
        SELECT session_id, course_id, 'UNKNOWN', request_reason 
        FROM counselling_sessions 
        WHERE course_id IS NOT NULL AND course_id > 0";
if ($conn->query($sql)) {
    $migrated = $conn->affected_rows;
    echo "<span style='color:green'>Done ($migrated rows migrated)</span><br>";
} else {
    echo "<span style='color:red'>Failed: " . $conn->error . "</span><br>";
}

// 4. Update risk_status table: ensure counselling_status column exists
$checkRiskColumn = $conn->query("SHOW COLUMNS FROM risk_status LIKE 'counselling_status'");
if ($checkRiskColumn->num_rows == 0) {
    echo "Adding counselling_status column to risk_status table... ";
    if ($conn->query("ALTER TABLE risk_status ADD COLUMN counselling_status ENUM('NOT_SENT', 'SENT', 'PENDING', 'ACCEPTED', 'SCHEDULED', 'COMPLETED', 'REJECTED') DEFAULT 'NOT_SENT'")) {
        echo "<span style='color:green'>Done</span><br>";
    } else {
        echo "<span style='color:red'>Failed: " . $conn->error . "</span><br>";
    }
} else {
    echo "Column 'counselling_status' already exists in risk_status.<br>";
}

echo "<br><b>Repair completed successfully.</b><br>";
echo "<p>Please return to the app. Any student with a mentor should now be send-able, and status messages should be clearer.</p>";
?>
