<?php
require_once 'db.php';

$course_id = 1026;
$res = $conn->query("SELECT course_id, course_name, course_code, faculty_id FROM courses WHERE course_id = $course_id");
$course = $res->fetch_assoc();
if (!$course) {
    echo "Course ID $course_id not found.\n";
    exit;
}
echo "Course ID: $course_id (Code: " . $course['course_code'] . ", Name: " . $course['course_name'] . ", Faculty ID: " . $course['faculty_id'] . ")\n";

// 2. Get Analysis History
echo "\nAnalysis History (Latest 3):\n";
$res = $conn->query("SELECT * FROM analysis_history WHERE course_id = $course_id ORDER BY created_at DESC LIMIT 3");
while ($row = $res->fetch_assoc()) {
    print_r($row);
}

// 3. Get Student Data & Risk Status (Latest Analysis)
$latest_analysis_id = 0;
$res = $conn->query("SELECT analysis_id FROM analysis_history WHERE course_id = $course_id ORDER BY created_at DESC LIMIT 1");
if ($row = $res->fetch_assoc()) {
    $latest_analysis_id = $row['analysis_id'];
}
echo "\nLatest Analysis ID: $latest_analysis_id\n";

echo "\nStudent Risk Data (First 10):\n";
$sql = "
    SELECT s.name, ar.attendance, ar.marks, rs.risk_level, rs.risk_score, rs.analysis_id
    FROM course_students cs
    JOIN students s ON s.student_id = cs.student_id
    LEFT JOIN academic_records ar ON ar.student_id = s.student_id AND ar.course_id = cs.course_id
    LEFT JOIN risk_status rs ON rs.student_id = s.student_id AND rs.course_id = cs.course_id AND rs.analysis_id = $latest_analysis_id
    WHERE cs.course_id = $course_id
    LIMIT 10
";
$res = $conn->query($sql);
while ($row = $res->fetch_assoc()) {
    echo sprintf("Name: %-15s | Att: %-3s | Mrks: %-3s | Level: %-6s | Score: %-4s | AnalID: %d\n", 
        $row['name'], $row['attendance'], $row['marks'], $row['risk_level'] ?? 'NULL', $row['risk_score'] ?? 'NULL', $row['analysis_id'] ?? 0);
}

echo "\n--- End Inspection ---\n";
