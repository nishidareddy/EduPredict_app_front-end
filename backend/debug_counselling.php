<?php
/**
 * Debug Counselling System
 * Run this in browser to check if everything is working
 * 
 * URL: http://localhost/edupredict_backend/debug_counselling.php
 */

require_once 'db.php';

header('Content-Type: text/html; charset=utf-8');
echo "<h1>EduPredict - Counselling System Debug</h1>";
echo "<style>body{font-family:Arial,sans-serif;margin:20px;} .ok{color:green;} .err{color:red;} table{border-collapse:collapse;margin:10px 0;} td,th{border:1px solid #ddd;padding:8px;}</style>";

// 1. Check counselling_sessions table structure
echo "<h2>1. Table Structure Check</h2>";

$result = $conn->query("SHOW COLUMNS FROM counselling_sessions");
if ($result) {
    echo "<table><tr><th>Field</th><th>Type</th><th>Status</th></tr>";
    $hasCourseId = false;
    $hasFailedStatus = false;
    while ($row = $result->fetch_assoc()) {
        $status = '✓';
        if ($row['Field'] === 'course_id') $hasCourseId = true;
        if ($row['Field'] === 'status' && strpos($row['Type'], 'failed') !== false) {
            $hasFailedStatus = true;
        }
        echo "<tr><td>{$row['Field']}</td><td>{$row['Type']}</td><td class='ok'>$status</td></tr>";
    }
    echo "</table>";
    
    if (!$hasCourseId) {
        echo "<p class='err'>⚠️ course_id column MISSING! Run migration_fix_enums.sql</p>";
    }
    if (!$hasFailedStatus) {
        echo "<p class='err'>⚠️ 'failed' status MISSING from ENUM! Run migration_fix_enums.sql</p>";
    }
} else {
    echo "<p class='err'>Error: " . $conn->error . "</p>";
}

// 2. Check notifications table
echo "<h2>2. Notifications Table Check</h2>";
$result = $conn->query("SHOW COLUMNS FROM notifications LIKE 'type'");
if ($result && $row = $result->fetch_assoc()) {
    echo "<p>Type column: {$row['Type']}</p>";
    if (strpos($row['Type'], 'error') === false) {
        echo "<p class='err'>⚠️ 'error' type MISSING from notifications ENUM!</p>";
    } else {
        echo "<p class='ok'>✓ Has 'error' type</p>";
    }
}

// 3. Check mentor_mentees table
echo "<h2>3. Mentor-Mentees Table Check</h2>";
$result = $conn->query("SHOW TABLES LIKE 'mentor_mentees'");
if ($result->num_rows > 0) {
    echo "<p class='ok'>✓ mentor_mentees table exists</p>";
    
    $count = $conn->query("SELECT COUNT(*) as cnt FROM mentor_mentees")->fetch_assoc();
    echo "<p>Entries in mentor_mentees: <b>{$count['cnt']}</b></p>";
    
    if ($count['cnt'] == 0) {
        echo "<p class='err'>⚠️ mentor_mentees is EMPTY! Run migration_role_isolation.sql</p>";
    }
} else {
    echo "<p class='err'>⚠️ mentor_mentees table MISSING! Run migration_role_isolation.sql</p>";
}

// 4. Check recent counselling sessions
echo "<h2>4. Recent Counselling Sessions (Last 10)</h2>";
$result = $conn->query("
    SELECT cs.session_id, cs.student_id, cs.mentor_id, cs.course_id, cs.status, cs.request_reason, cs.created_at,
           s.name as student_name, u.name as mentor_name
    FROM counselling_sessions cs
    LEFT JOIN students s ON cs.student_id = s.student_id
    LEFT JOIN users u ON cs.mentor_id = u.user_id
    ORDER BY cs.created_at DESC LIMIT 10
");
if ($result && $result->num_rows > 0) {
    echo "<table><tr><th>ID</th><th>Student</th><th>Mentor</th><th>Course</th><th>Status</th><th>Created</th></tr>";
    while ($row = $result->fetch_assoc()) {
        $mentorName = $row['mentor_name'] ?? "<span class='err'>NULL (ID: {$row['mentor_id']})</span>";
        echo "<tr><td>{$row['session_id']}</td><td>{$row['student_name']}</td><td>$mentorName</td><td>{$row['course_id']}</td><td>{$row['status']}</td><td>{$row['created_at']}</td></tr>";
    }
    echo "</table>";
} else {
    echo "<p class='err'>No counselling sessions found</p>";
}

// 5. Check recent notifications
echo "<h2>5. Recent Notifications (Last 10)</h2>";
$result = $conn->query("
    SELECT n.notification_id, n.user_id, u.name as user_name, n.title, n.type, n.is_read, n.created_at
    FROM notifications n
    LEFT JOIN users u ON n.user_id = u.user_id
    ORDER BY n.created_at DESC LIMIT 10
");
if ($result && $result->num_rows > 0) {
    echo "<table><tr><th>ID</th><th>User</th><th>Title</th><th>Type</th><th>Read</th><th>Created</th></tr>";
    while ($row = $result->fetch_assoc()) {
        echo "<tr><td>{$row['notification_id']}</td><td>{$row['user_name']} (ID:{$row['user_id']})</td><td>{$row['title']}</td><td>{$row['type']}</td><td>" . ($row['is_read'] ? 'Yes' : 'No') . "</td><td>{$row['created_at']}</td></tr>";
    }
    echo "</table>";
} else {
    echo "<p>No notifications found</p>";
}

// 6. Check students with mentor assignments
echo "<h2>6. Students with Mentor Assignments</h2>";
$result = $conn->query("
    SELECT s.student_id, s.reg_no, s.name, s.mentor_id, u.name as mentor_name
    FROM students s
    LEFT JOIN users u ON s.mentor_id = u.user_id
    WHERE s.mentor_id IS NOT NULL AND s.mentor_id > 0
    LIMIT 10
");
if ($result && $result->num_rows > 0) {
    echo "<table><tr><th>Student ID</th><th>Reg No</th><th>Name</th><th>Mentor ID</th><th>Mentor Name</th></tr>";
    while ($row = $result->fetch_assoc()) {
        $mentorName = $row['mentor_name'] ?? "<span class='err'>INVALID</span>";
        echo "<tr><td>{$row['student_id']}</td><td>{$row['reg_no']}</td><td>{$row['name']}</td><td>{$row['mentor_id']}</td><td>$mentorName</td></tr>";
    }
    echo "</table>";
} else {
    echo "<p class='err'>⚠️ No students have mentor_id assigned in students table!</p>";
}

// 7. Summary
echo "<h2>7. Required Migrations</h2>";
echo "<ul>";
echo "<li><a href='migration_fix_enums.sql'>migration_fix_enums.sql</a> - Adds course_id and 'failed' status</li>";
echo "<li><a href='migration_role_isolation.sql'>migration_role_isolation.sql</a> - Creates mentor_mentees table</li>";
echo "</ul>";
echo "<p><b>Run these in phpMyAdmin if you see any ⚠️ warnings above.</b></p>";

$conn->close();
?>
