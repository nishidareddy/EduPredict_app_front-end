<?php
/**
 * EduPredict - Faculty Dashboard API
 * Returns dashboard statistics and courses for faculty
 * 
 * GET /faculty_dashboard.php?user_id=X
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    sendResponse("error", null, "Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

$user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;

if (empty($user_id)) {
    sendResponse("error", null, "User ID is required");
}

$data = [];

// Get user info
$stmt = $conn->prepare("SELECT name FROM users WHERE user_id = ?");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$user = $stmt->get_result()->fetch_assoc();
$data['user_name'] = $user['name'];

// Get faculty's courses with full details
$stmt = $conn->prepare("
    SELECT c.course_id, c.course_code, c.course_name, c.slot, c.start_date, c.end_date, c.student_type,
           (SELECT COUNT(*) FROM course_students cs WHERE cs.course_id = c.course_id) as student_count
    FROM courses c 
    WHERE c.faculty_id = ?
    ORDER BY c.created_at DESC
");
$stmt->bind_param("i", $user_id);
$stmt->execute();
$courses = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

// Add risk summary for each course
foreach ($courses as &$course) {
    $cid = $course['course_id'];
    
    // Get the latest analysis_id for this course
    $latestAnalysis = $conn->query("SELECT analysis_id FROM analysis_history WHERE course_id = $cid ORDER BY created_at DESC LIMIT 1");
    $analysis_id = 0;
    if ($latestAnalysis && $latestAnalysis->num_rows > 0) {
        $analysis_id = $latestAnalysis->fetch_assoc()['analysis_id'];
    }

    $result = $conn->query("SELECT risk_level, COUNT(*) as count FROM risk_status WHERE course_id = $cid AND analysis_id = $analysis_id GROUP BY risk_level");
    $course['risk_summary'] = [];
    while ($row = $result->fetch_assoc()) {
        $course['risk_summary'][$row['risk_level']] = intval($row['count']);
    }
}
unset($course); // Break the reference to the last element

$data['courses'] = $courses;
$data['total_courses'] = count($courses);

// Risk summary across all faculty's courses (Sum of all course summaries)
$safe_count = 0;
$low_count = 0;
$medium_count = 0;
$high_count = 0;

foreach ($courses as $course) {
    if (isset($course['risk_summary'])) {
        $safe_count += isset($course['risk_summary']['SAFE']) ? $course['risk_summary']['SAFE'] : 0;
        $low_count += isset($course['risk_summary']['LOW']) ? $course['risk_summary']['LOW'] : 0;
        $medium_count += isset($course['risk_summary']['MEDIUM']) ? $course['risk_summary']['MEDIUM'] : 0;
        $high_count += isset($course['risk_summary']['HIGH']) ? $course['risk_summary']['HIGH'] : 0;
    }
}

$data['safe_count'] = $safe_count;
$data['low_risk_count'] = $low_count;
$data['medium_risk_count'] = $medium_count;
$data['high_risk_count'] = $high_count;
$data['total_students'] = $safe_count + $low_count + $medium_count + $high_count;

sendResponse("success", $data);
?>
