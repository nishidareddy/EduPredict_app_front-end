<?php
require_once 'db.php';

$sqlFile = 'update_trends_schema.sql';
if (!file_exists($sqlFile)) {
    die("SQL file not found.");
}

$sql = file_get_contents($sqlFile);
$queries = explode(';', $sql);

echo "Running Migration...\n";

foreach ($queries as $query) {
    $query = trim($query);
    if (!empty($query)) {
        try {
            if ($conn->query($query) === TRUE) {
                echo "Success: " . substr($query, 0, 50) . "...\n";
            } else {
                echo "Warning: " . $conn->error . "\n";
            }
        } catch (Exception $e) {
            echo "Error/Warning: " . $e->getMessage() . "\n";
        }
    }
}

echo "Migration Completed.\n";
?>
