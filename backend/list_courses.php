<?php
require_once 'db.php';
$res = $conn->query("SELECT * FROM courses");
while ($row = $res->fetch_assoc()) {
    echo $row['course_id'] . " | " . $row['course_code'] . " | " . $row['course_name'] . "\n";
}
echo "Total: " . $res->num_rows . "\n";
