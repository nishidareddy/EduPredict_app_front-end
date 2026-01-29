<?php
/**
 * Debug Trends - Check analysis_history data
 * GET /debug_trends.php?course_id=X
 */

require_once 'db.php';

header('Content-Type: application/json');

$course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;

if (empty($course_id)) {
    echo json_encode(['error' => 'course_id required']);
    exit;
}

// Get all analysis history for this course
$stmt = $conn->prepare("SELECT * FROM analysis_history WHERE course_id = ? ORDER BY analysis_id DESC LIMIT 5");
$stmt->bind_param("i", $course_id);
$stmt->execute();
$history = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

// Get course info
$courseStmt = $conn->prepare("SELECT course_name, course_code FROM courses WHERE course_id = ?");
$courseStmt->bind_param("i", $course_id);
$courseStmt->execute();
$course = $courseStmt->get_result()->fetch_assoc();

// Calculate what the trends would be
$trends = [
    'has_analysis' => false,
    'has_comparison' => false,
    'attendance_change' => 0,
    'marks_change' => 0
];

if (count($history) >= 1) {
    $trends['has_analysis'] = true;
    $trends['current_avg_attendance'] = $history[0]['avg_attendance'];
    $trends['current_avg_marks'] = $history[0]['avg_marks'];
    $trends['current_analysis_date'] = $history[0]['created_at'];
}

if (count($history) >= 2) {
    $trends['has_comparison'] = true;
    $trends['prev_avg_attendance'] = $history[1]['avg_attendance'];
    $trends['prev_avg_marks'] = $history[1]['avg_marks'];
    $trends['prev_analysis_date'] = $history[1]['created_at'];
    $trends['attendance_change'] = round(floatval($history[0]['avg_attendance']) - floatval($history[1]['avg_attendance']), 1);
    $trends['marks_change'] = round(floatval($history[0]['avg_marks']) - floatval($history[1]['avg_marks']), 1);
}

echo json_encode([
    'course' => $course,
    'analysis_history_count' => count($history),
    'analysis_history' => $history,
    'calculated_trends' => $trends,
    'message' => count($history) < 2 ? 'Need at least 2 analysis runs for comparison trends' : 'Comparison data available'
], JSON_PRETTY_PRINT);
?>
