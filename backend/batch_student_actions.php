<?php
/**
 * EduPredict - Batch Student Actions API
 * Handle batch actions: notify all parents, send all to counselling
 * 
 * POST /batch_student_actions.php
 * Body: action (notify_all_parents | send_all_counselling), course_id, faculty_id, filter
 */

require_once 'db.php';
require_once 'mailer.php';
require_once 'mail/send_parent_mail.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$action = getPostData('action');
$course_id = intval(getPostData('course_id'));
$faculty_id = intval(getPostData('faculty_id'));
$filter = getPostData('filter', 'high'); // Only process high-risk by default

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

// Get students based on filter
$query = "
    SELECT s.student_id, s.name, s.reg_no, s.email, s.parent_email, s.mentor_id, s.last_notified_risk,
           rs.risk_level, rs.risk_factors
    FROM students s
    JOIN course_students cs ON s.student_id = cs.student_id
    LEFT JOIN risk_status rs ON rs.risk_id = (
        SELECT MAX(risk_id) FROM risk_status rs2 
        WHERE rs2.student_id = s.student_id AND rs2.course_id = cs.course_id
    )
    WHERE cs.course_id = ?
";

// Apply filter - handle SAFE differently since it may be NULL
// If specific student_ids provided (e.g. from selection), use those
$student_ids = getPostData('student_ids');

if (!empty($student_ids)) {
    // Sanitize and filter by specific IDs
    $ids = implode(',', array_map('intval', explode(',', $student_ids)));
    if (!empty($ids)) {
        $query .= " AND s.student_id IN ($ids)";
    }
} else if ($filter !== 'all') {
    if ($filter === 'safe') {
        $query .= " AND (rs.risk_level IS NULL OR rs.risk_level = 'SAFE')";
    } else {
        $query .= " AND rs.risk_level = UPPER('$filter')";
    }
}

$stmt = $conn->prepare($query);
$stmt->bind_param("i", $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

$success_count = 0;
$failed_count = 0;
$messages = [];

switch ($action) {
    case 'notify_all_parents':
        // Check if specific students were selected (manual selection bypasses spam prevention)
        $manualSelection = !empty($student_ids);
        
        foreach ($students as $student) {
            $currentRisk = $student['risk_level'] ?? 'SAFE';
            $lastRisk = $student['last_notified_risk'] ?? '';
            
            // Spam Prevention: Only apply if this is NOT a manual selection
            if (!$manualSelection) {
                $isRiskHigher = false;
                if ($currentRisk === 'HIGH' && ($lastRisk === 'MEDIUM' || $lastRisk === 'LOW' || $lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;
                if ($currentRisk === 'MEDIUM' && ($lastRisk === 'LOW' || $lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;
                if ($currentRisk === 'LOW' && ($lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;

                if (!$isRiskHigher || $currentRisk === 'SAFE') {
                     $failed_count++; // Count skipped as failed in simple count, or we can add a skipped counter
                     continue;
                }
            } else {
                // For manual selection, skip only if SAFE
                if ($currentRisk === 'SAFE') {
                    $failed_count++;
                    continue;
                }
            }

            $reason = formatRiskFactorsForParent($student['risk_factors']);
            $success = sendParentMail($student['parent_email'], $student['name'], $currentRisk, $reason, $student['student_id']);
            
            if ($success) {
                $success_count++;
            } else {
                $failed_count++;
            }
        }
        
        createNotification($conn, $faculty_id, "Batch Parent Notification", 
            "Notifications sent to $success_count parents ($failed_count failed)", "info");
        
        sendResponse("success", [
            "sent" => $success_count,
            "failed" => $failed_count
        ], "Notified $success_count parents");
        break;
        
    case 'send_all_counselling':
        $debug_failures = [];
        $skipped_count = 0;
        foreach ($students as $student) {
            $mentor_id = intval($student['mentor_id']);
            
            // Validate Mentor Assignment
            if ($mentor_id <= 0) {
                $failed_count++;
                $debug_failures[] = "Student {$student['student_id']}: No Mentor Assigned";
                continue; // No mentor assigned
            }
            
            // Check Mentor Status in DB
            $mentorCheck = $conn->query("SELECT status, role FROM users WHERE user_id = $mentor_id");
            if ($mentorCheck && $mentorCheck->num_rows > 0) {
                $mentor = $mentorCheck->fetch_assoc();
                
                // Allow 'faculty' role as well
                $status = strtolower($mentor['status'] ?? '');
                $role = strtolower($mentor['role'] ?? '');
                
                if (($status !== 'active' && $status !== '1') || ($role !== 'mentor' && $role !== 'faculty')) {
                     $failed_count++;
                     $debug_failures[] = "Student {$student['student_id']}: Mentor Inactive/Invalid Role ($status, $role)";
                     continue; // Mentor inactive or invalid role
                }
                
                // 1. Find or create 'requested' session for student and mentor
                $checkSession = $conn->query("SELECT session_id FROM counselling_sessions 
                    WHERE student_id = {$student['student_id']} AND mentor_id = $mentor_id 
                    AND status = 'requested'");
                    
                $session_id = 0;
                if ($checkSession && $checkSession->num_rows > 0) {
                    $session_id = $checkSession->fetch_assoc()['session_id'];
                } else {
                    $conn->query("INSERT INTO counselling_sessions (student_id, mentor_id, status) VALUES ({$student['student_id']}, $mentor_id, 'requested')");
                    $session_id = $conn->insert_id;
                }

                if ($session_id > 0) {
                    // 2. Map course to session
                    $riskLevel = $student['risk_level'] ?? 'UNKNOWN';
                    $reason = "Batch Action: Faculty requested counselling ($riskLevel).";
                    
                    $mapStmt = $conn->prepare("INSERT INTO counselling_session_courses (session_id, course_id, risk_level, request_reason) 
                                             VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE risk_level = VALUES(risk_level), request_reason = VALUES(request_reason)");
                    $mapStmt->bind_param("iiss", $session_id, $course_id, $riskLevel, $reason);

                    if ($mapStmt->execute()) {
                        $success_count++;
                        
                        // Update risk_status to SENT
                        $conn->query("UPDATE risk_status SET counselling_status = 'SENT' WHERE student_id = {$student['student_id']} AND course_id = $course_id");
                        
                        // Notify mentor
                        createNotification($conn, $mentor_id, 'Counselling Update', "Request update for {$student['name']}", 'alert');
                    } else {
                        $failed_count++;
                        $debug_failures[] = "Student {$student['student_id']}: Map Error - " . $conn->error;
                    }
                } else {
                    $failed_count++;
                    $debug_failures[] = "Student {$student['student_id']}: Session Creation Error - " . $conn->error;
                }
            } else {
                $failed_count++; // Invalid mentor ID
                $debug_failures[] = "Student {$student['student_id']}: Invalid Mentor ID $mentor_id (Not found in users)";
            }
        }
        
        createNotification($conn, $faculty_id, "Batch Counselling Sent", 
            "$success_count counselling requests sent ($failed_count failed/skipped)", "info");
        
        
        sendResponse("success", [
            'sent' => $success_count, 
            'skipped' => $skipped_count,
            'failed' => $failed_count, 
            'details' => $debug_failures
        ], "Counselling: $success_count sent, $skipped_count skipped (already exists), $failed_count failed (invalid mentor)");
        break;
        
    default:
        sendResponse("error", null, "Invalid action");
}

function createNotification($conn, $user_id, $title, $message, $type = 'info') {
    $stmt = $conn->prepare("INSERT INTO notifications (user_id, title, message, type, created_at) VALUES (?, ?, ?, ?, NOW())");
    if (!$stmt) {
        error_log("createNotification: Prepare failed - " . $conn->error);
        return false;
    }
    $stmt->bind_param("isss", $user_id, $title, $message, $type);
    $result = $stmt->execute();
    if (!$result) {
        error_log("createNotification: Execute failed - " . $stmt->error);
    }
    return $result;
}
?>
