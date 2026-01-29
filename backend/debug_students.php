<?php
/**
 * DEBUG: Check for duplicates in course_students query
 * Run this in browser: http://your-server/backend/debug_students.php?course_id=17
 */

require_once 'db.php';

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;

if ($course_id == 0) {
    die("Usage: debug_students.php?course_id=X");
}

header('Content-Type: text/plain');

echo "=== DEBUG: Students Query for Course $course_id ===\n\n";

// Direct query from course_students
$q1 = $conn->query("SELECT COUNT(*) as total_rows FROM course_students WHERE course_id = $course_id");
$r1 = $q1->fetch_assoc();
echo "1. course_students rows: " . $r1['total_rows'] . "\n";

$q2 = $conn->query("SELECT COUNT(DISTINCT student_id) as unique_students FROM course_students WHERE course_id = $course_id");
$r2 = $q2->fetch_assoc();
echo "2. Unique student_ids: " . $r2['unique_students'] . "\n";

// Check for duplicates
$q3 = $conn->query("SELECT student_id, COUNT(*) as cnt FROM course_students WHERE course_id = $course_id GROUP BY student_id HAVING COUNT(*) > 1");
echo "3. Duplicate enrollments: " . $q3->num_rows . "\n";

if ($q3->num_rows > 0) {
    echo "\n   DUPLICATES FOUND:\n";
    while ($row = $q3->fetch_assoc()) {
        echo "   - student_id " . $row['student_id'] . " appears " . $row['cnt'] . " times\n";
    }
}

// Check academic_records
$q4 = $conn->query("SELECT COUNT(*) as total FROM academic_records WHERE course_id = $course_id");
$r4 = $q4->fetch_assoc();
echo "\n4. academic_records rows: " . $r4['total'] . "\n";

// The actual query used by faculty_course_students
echo "\n=== SIMULATING API QUERY ===\n";

$query = "
    SELECT DISTINCT s.student_id, s.reg_no, s.name
    FROM course_students cs
    JOIN students s ON s.student_id = cs.student_id
    WHERE cs.course_id = $course_id
";
$result = $conn->query($query);

echo "5. API query returns: " . $result->num_rows . " rows\n";

// Check if query itself produces duplicates
$ids = [];
while ($row = $result->fetch_assoc()) {
    if (isset($ids[$row['student_id']])) {
        echo "   DUPLICATE in query result: " . $row['student_id'] . "\n";
    }
    $ids[$row['student_id']] = true;
}
echo "6. Unique in result: " . count($ids) . "\n";

// Summary
echo "\n=== SUMMARY ===\n";
if ($r1['total_rows'] == $r2['unique_students'] && $r2['unique_students'] == count($ids)) {
    echo "✅ NO DUPLICATES DETECTED\n";
} else {
    echo "❌ DUPLICATES EXIST - Need to run fix_db.php\n";
}

// Check unique constraints
echo "\n=== UNIQUE CONSTRAINTS ===\n";
$indexes = $conn->query("SHOW INDEX FROM course_students WHERE Key_name LIKE '%unique%'");
echo "course_students unique indexes: " . $indexes->num_rows . "\n";

$indexes2 = $conn->query("SHOW INDEX FROM academic_records WHERE Key_name LIKE '%unique%'");
echo "academic_records unique indexes: " . $indexes2->num_rows . "\n";

echo "\n=== DONE ===\n";
?>
