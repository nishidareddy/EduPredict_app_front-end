<?php
require_once 'db.php';

echo "--- Users (Mentors/Faculty) ---\n";
$res = $conn->query("SELECT user_id, name, email, role, status FROM users");
while($row = $res->fetch_assoc()) {
    echo "ID: {$row['user_id']} Role: {$row['role']} Status: {$row['status']}\n";
}

echo "\n--- Students & Mentors ---\n";
// Show students, particularly those involved in "20 students" (limit 50)
$res = $conn->query("SELECT s.student_id, s.name, s.mentor_id, u.role as m_role, u.status as m_status 
                     FROM students s 
                     LEFT JOIN users u ON s.mentor_id = u.user_id 
                     ORDER BY s.student_id DESC
                     LIMIT 50");
while($row = $res->fetch_assoc()) {
    // Check validity logic here to highlight issues
    $valid = "OK";
    $mid = intval($row['mentor_id']);
    if ($mid <= 0) $valid = "NO_MENTOR";
    else if (!$row['m_role']) $valid = "MENTOR_NOT_FOUND";
    else {
        $status = strtolower($row['m_status']);
        $role = strtolower($row['m_role']);
        if (($status !== 'active' && $status !== '1') || ($role !== 'mentor' && $role !== 'faculty')) {
            $valid = "INVALID_STATUS_ROLE ($status, $role)";
        }
    }
    
    echo "Stud: {$row['student_id']} MenID: {$row['mentor_id']} -> {$valid} (Role: {$row['m_role']} Stat: {$row['m_status']})\n";
}
?>
