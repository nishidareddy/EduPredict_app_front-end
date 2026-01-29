<?php
require_once 'db.php';
$res = $conn->query("DESCRIBE counselling_sessions");
echo "--- counselling_sessions columns ---\n";
while($row = $res->fetch_assoc()) {
    echo "Field: {$row['Field']} Type: {$row['Type']}\n";
}

$res = $conn->query("DESCRIBE risk_status");
echo "\n--- risk_status columns ---\n";
while($row = $res->fetch_assoc()) {
    echo "Field: {$row['Field']} Type: {$row['Type']}\n";
}
?>
