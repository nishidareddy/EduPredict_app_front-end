<?php
// simulate_trends.php
// Updates academic records to simulate changes for testing Trends & Alerts

require_once 'db.php';

$course_id = 24; // Using the course we've been testing

echo "<h2>Simulating Trends for Course $course_id</h2>";

// 1. Get current students
$stmt = $conn->prepare("SELECT student_id, name FROM students WHERE student_id IN (SELECT student_id FROM course_students WHERE course_id = ?)");
$stmt->bind_param("i", $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

echo "Found " . count($students) . " students.<br>";

// 2. Modify Academic Records to create trends
// Scenario: 
// - First 5 students: Attendance drops drastically (Safe -> Risk, Alert: Dropped below 75%)
// - Next 5 students: Marks improve drastically (High Risk -> Low/Safe, Alert: Improved)
// - Rest: Minor random fluctuations

$count = 0;
foreach ($students as $student) {
    $sid = $student['student_id'];
    
    // Default values
    $new_att = rand(80, 95);
    $new_marks = rand(60, 85);
    
    if ($count < 5) {
        // GROUP A: Attendance Drop (Risk Worsens)
        $new_att = 60; // Critical
        $new_marks = 55; // weak
        echo "Student {$student['name']}: Simulating Attendance DROP to 60%<br>";
    } elseif ($count < 10) {
        // GROUP B: Marks Improvement (Risk Improves)
        $new_att = 95;
        $new_marks = 92; // Excellent
        echo "Student {$student['name']}: Simulating Marks IMPROVEMENT to 92%<br>";
    }
    
    // Update Academic Record
    // Check if record exists
    $check = $conn->query("SELECT record_id FROM academic_records WHERE student_id = $sid AND course_id = $course_id");
    if ($check->num_rows > 0) {
        $update = $conn->prepare("UPDATE academic_records SET attendance = ?, marks = ?, updated_at = NOW() WHERE student_id = ? AND course_id = ?");
        $update->bind_param("ddii", $new_att, $new_marks, $sid, $course_id);
        $update->execute();
    } else {
        $insert = $conn->prepare("INSERT INTO academic_records (student_id, course_id, attendance, marks) VALUES (?, ?, ?, ?)");
        $insert->bind_param("iidd", $sid, $course_id, $new_att, $new_marks);
        $insert->execute();
    }
    
    $count++;
}

echo "<hr>Data Updated. Triggering Analysis...<br>";

// 3. Trigger Analysis (using full absolute URL if needed, or localhost)
// Since we are running this ON the server (via Invoke-WebRequest to localhost), 
// we can just call the run_analysis via cURL to itself
$ch = curl_init();
curl_setopt($ch, CURLOPT_URL, "http://localhost/edupredict_backend/run_analysis.php");
curl_setopt($ch, CURLOPT_POST, 1);
curl_setopt($ch, CURLOPT_POSTFIELDS, http_build_query(['course_id' => $course_id]));
curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
$response = curl_exec($ch);
curl_close($ch);

echo "Analysis Response: " . htmlspecialchars($response);
?>
