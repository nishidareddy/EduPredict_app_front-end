<?php
/**
 * EduPredict - Counselling Sessions API
 * Manage counselling requests and sessions
 * 
 * GET /counselling.php?mentor_id=X&status=requested|pending|completed
 * POST /counselling.php - Create request, accept, reject, schedule, complete
 */

require_once 'db.php';

$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'GET') {
    $mentor_id = isset($_GET['mentor_id']) ? intval($_GET['mentor_id']) : 0;
    $status = isset($_GET['status']) ? $_GET['status'] : 'all';
    
    if (empty($mentor_id)) {
        sendResponse("error", null, "Mentor ID is required");
    }
    
    // We fetch sessions and their associated courses
    $query = "
        SELECT 
            cs.session_id, cs.student_id, cs.mentor_id, cs.status, cs.request_reason,
            cs.scheduled_date, cs.scheduled_time, cs.mode, cs.notes, cs.created_at,
            s.name as student_name, s.reg_no, s.department,
            csc.course_id, csc.risk_level, csc.request_reason as course_reason,
            c.course_code, c.course_name, c.slot,
            ar.attendance, ar.marks, ar.attempts, ar.fee_paid
        FROM counselling_sessions cs
        JOIN students s ON cs.student_id = s.student_id
        LEFT JOIN counselling_session_courses csc ON cs.session_id = csc.session_id
        LEFT JOIN courses c ON csc.course_id = c.course_id
        LEFT JOIN academic_records ar ON s.student_id = ar.student_id AND csc.course_id = ar.course_id
        WHERE cs.mentor_id = ? AND cs.mentor_cleared = 0
    ";
    
    if ($status !== 'all') {
        $query .= " AND cs.status = ?";
    }
    
    $query .= " ORDER BY cs.created_at DESC";
    
    $stmt = $conn->prepare($query);
    if ($status !== 'all') {
        $stmt->bind_param("is", $mentor_id, $status);
    } else {
        $stmt->bind_param("i", $mentor_id);
    }
    $stmt->execute();
    $raw_results = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
    
    // Aggregate by session_id
    $sessions = [];
    foreach ($raw_results as $row) {
        $sid = $row['session_id'];
        if (!isset($sessions[$sid])) {
            $sessions[$sid] = [
                'session_id' => $row['session_id'],
                'student_id' => $row['student_id'],
                'student_name' => $row['student_name'],
                'reg_no' => $row['reg_no'],
                'department' => $row['department'],
                'status' => $row['status'],
                'request_reason' => $row['request_reason'],
                'scheduled_date' => $row['scheduled_date'],
                'scheduled_time' => $row['scheduled_time'],
                'mode' => $row['mode'],
                'notes' => $row['notes'],
                'created_at' => $row['created_at'],
                'courses' => []
            ];
        }
        
        if ($row['course_id']) {
            $sessions[$sid]['courses'][] = [
                'course_id' => $row['course_id'],
                'course_code' => $row['course_code'],
                'course_name' => $row['course_name'],
                'slot' => $row['slot'],
                'risk_level' => $row['risk_level'],
                'reason' => $row['course_reason'],
                'attendance' => $row['attendance'],
                'marks' => $row['marks'],
                'attempts' => $row['attempts'],
                'fee_paid' => $row['fee_paid']
            ];
        }
    }
    
    // Convert associative to indexed array
    $sessions = array_values($sessions);
    
    sendResponse("success", ["sessions" => $sessions, "count" => count($sessions)]);
    
} elseif ($method === 'POST') {
    $action = getPostData('action'); 
    
    switch ($action) {
        case 'request':
            $student_id = getPostData('student_id');
            $mentor_id = getPostData('mentor_id');
            $course_id = getPostData('course_id');
            $risk_level = getPostData('risk_level', 'UNKNOWN');
            $reason = getPostData('reason');
            
            if (empty($student_id) || empty($mentor_id)) {
                sendResponse("error", null, "Student ID and Mentor ID are required");
            }
            
            // Check for existing 'requested' session for this student and mentor
            $stmt = $conn->prepare("SELECT session_id FROM counselling_sessions WHERE student_id = ? AND mentor_id = ? AND status = 'requested' LIMIT 1");
            $stmt->bind_param("ii", $student_id, $mentor_id);
            $stmt->execute();
            $existing = $stmt->get_result()->fetch_assoc();
            
            $session_id = 0;
            $new_session = false;
            
            if ($existing) {
                $session_id = $existing['session_id'];
            } else {
                $stmt = $conn->prepare("INSERT INTO counselling_sessions (student_id, mentor_id, status, request_reason) VALUES (?, ?, 'requested', ?)");
                $stmt->bind_param("iis", $student_id, $mentor_id, $reason);
                if ($stmt->execute()) {
                    $session_id = $conn->insert_id;
                    $new_session = true;
                }
            }
            
            if ($session_id > 0) {
                // Add course to mapping (or update if exists)
                if ($course_id) {
                    $stmt = $conn->prepare("INSERT INTO counselling_session_courses (session_id, course_id, risk_level, request_reason) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE risk_level = VALUES(risk_level), request_reason = VALUES(request_reason)");
                    $stmt->bind_param("iiss", $session_id, $course_id, $risk_level, $reason);
                    if ($stmt->execute()) {
                        // Update risk_status for immediate faculty-side UI feedback
                        $updateRisk = $conn->prepare("UPDATE risk_status SET counselling_status = 'SENT' WHERE student_id = ? AND course_id = ?");
                        $updateRisk->bind_param("ii", $student_id, $course_id);
                        $updateRisk->execute();
                    }
                }
                
                if ($new_session) {
                    createNotification($conn, $mentor_id, "New Counselling Request", "New counselling request for student", "alert");
                }
                sendResponse("success", ["session_id" => $session_id], "Counselling requested successfully");
            } else {
                sendResponse("error", null, "Failed to process request");
            }
            break;
            
        case 'accept':
            $session_id = getPostData('session_id');
            
            $stmt = $conn->prepare("UPDATE counselling_sessions SET status = 'pending' WHERE session_id = ?");
            $stmt->bind_param("i", $session_id);
            
            if ($stmt->execute()) {
                // Sync ALL courses in this session with risk_status
                $sql = "UPDATE risk_status rs 
                        JOIN counselling_session_courses csc ON rs.student_id = (SELECT student_id FROM counselling_sessions WHERE session_id = ?) 
                             AND rs.course_id = csc.course_id
                        SET rs.counselling_status = 'ACCEPTED' 
                        WHERE csc.session_id = ?";
                $stmtSync = $conn->prepare($sql);
                $stmtSync->bind_param("ii", $session_id, $session_id);
                $stmtSync->execute();
                
                sendResponse("success", null, "Request accepted");
            } else {
                sendResponse("error", null, "Failed to accept request");
            }
            break;
            
        case 'reject':
            $session_id = getPostData('session_id');
            $reason = getPostData('reason');
            
            $stmt = $conn->prepare("UPDATE counselling_sessions SET status = 'rejected', notes = ? WHERE session_id = ?");
            $stmt->bind_param("si", $reason, $session_id);
            
            if ($stmt->execute()) {
                // Sync ALL courses in this session with risk_status
                $sql = "UPDATE risk_status rs 
                        JOIN counselling_session_courses csc ON rs.student_id = (SELECT student_id FROM counselling_sessions WHERE session_id = ?) 
                             AND rs.course_id = csc.course_id
                        SET rs.counselling_status = 'REJECTED' 
                        WHERE csc.session_id = ?";
                $stmtSync = $conn->prepare($sql);
                $stmtSync->bind_param("ii", $session_id, $session_id);
                $stmtSync->execute();
                
                sendResponse("success", null, "Request rejected");
            } else {
                sendResponse("error", null, "Failed to reject request");
            }
            break;
            
        case 'schedule':
            $session_id = getPostData('session_id');
            $date = getPostData('date');
            $time = getPostData('time');
            $mode = getPostData('mode', 'in-person');
            
            if (empty($session_id) || empty($date) || empty($time)) {
                sendResponse("error", null, "Session ID, date, and time are required");
            }
            
            $formatted_date = date('Y-m-d', strtotime($date));
            if (!$formatted_date) {
                 sendResponse("error", null, "Invalid date format");
            }

            $stmt = $conn->prepare("UPDATE counselling_sessions SET scheduled_date = ?, scheduled_time = ?, mode = ?, status = 'pending' WHERE session_id = ?");
            $stmt->bind_param("sssi", $formatted_date, $time, $mode, $session_id);
            
            if ($stmt->execute()) {
                $studentQuery = $conn->prepare("SELECT student_id, mentor_id FROM counselling_sessions WHERE session_id = ?");
                $studentQuery->bind_param("i", $session_id);
                $studentQuery->execute();
                $sRes = $studentQuery->get_result()->fetch_assoc();
                
                if ($sRes) {
                    require_once 'mailer.php';
                    $msg = "Counselling session has been scheduled on $formatted_date at $time.";
                    sendParentNotification($conn, $sRes['student_id'], "Counselling Scheduled", $msg);
                }
                
                sendResponse("success", null, "Session scheduled");
            } else {
                sendResponse("error", null, "Failed to schedule session");
            }
            break;
            
        case 'complete':
            $session_id = getPostData('session_id');
            $notes = getPostData('notes');
            
            if (empty($session_id)) {
                sendResponse("error", null, "Session ID is required");
            }
            
            $stmt = $conn->prepare("UPDATE counselling_sessions SET status = 'completed', notes = ? WHERE session_id = ?");
            $stmt->bind_param("si", $notes, $session_id);
            
            if ($stmt->execute()) {
                // Sync ALL courses in this session with risk_status
                $sql = "UPDATE risk_status rs 
                        JOIN counselling_session_courses csc ON rs.student_id = (SELECT student_id FROM counselling_sessions WHERE session_id = ?) 
                             AND rs.course_id = csc.course_id
                        SET rs.counselling_status = 'COMPLETED' 
                        WHERE csc.session_id = ?";
                $stmtSync = $conn->prepare($sql);
                $stmtSync->bind_param("ii", $session_id, $session_id);
                $stmtSync->execute();
                
                sendResponse("success", null, "Session completed");
            } else {
                sendResponse("error", null, "Failed to complete session");
            }
            break;
            
        case 'clear_completed':
            // Mark completed sessions as cleared for this mentor (don't delete for faculty)
            $mentor_id = getPostData('mentor_id');
            
            if (empty($mentor_id)) {
                sendResponse("error", null, "Mentor ID is required");
            }
            
            $stmt = $conn->prepare("UPDATE counselling_sessions SET mentor_cleared = 1 WHERE mentor_id = ? AND status = 'completed'");
            $stmt->bind_param("i", $mentor_id);
            
            if ($stmt->execute()) {
                $affected = $stmt->affected_rows;
                // Note: We NO LONGER reset risk_status here because Faculty might still need to see it.
                // Resetting risk_status is now exclusively managed by Faculty clearing.
                sendResponse("success", ["affected" => $affected], "Completed sessions hidden for mentor");
            } else {
                sendResponse("error", null, "Failed to hide sessions");
            }
            break;

        case 'clear_rejected':
            // Mark rejected sessions as cleared for this mentor
            $mentor_id = getPostData('mentor_id');
            
            if (empty($mentor_id)) {
                sendResponse("error", null, "Mentor ID is required");
            }
            
            $stmt = $conn->prepare("UPDATE counselling_sessions SET mentor_cleared = 1 WHERE mentor_id = ? AND status = 'rejected'");
            $stmt->bind_param("i", $mentor_id);
            
            if ($stmt->execute()) {
                $affected = $stmt->affected_rows;
                sendResponse("success", ["affected" => $affected], "Rejected sessions hidden for mentor");
            } else {
                sendResponse("error", null, "Failed to hide sessions");
            }
            break;
            
        default:
            sendResponse("error", null, "Invalid action");
    }
} else {
    sendResponse("error", null, "Invalid request method");
}

function createNotification($conn, $user_id, $title, $message, $type = 'info') {
    $stmt = $conn->prepare("INSERT INTO notifications (user_id, title, message, type) VALUES (?, ?, ?, ?)");
    $stmt->bind_param("isss", $user_id, $title, $message, $type);
    $stmt->execute();
}

/**
 * Format risk_factors JSON into readable text
 * @param string|null $riskFactorsJson JSON string of risk factors
 * @param string $fallbackReason Fallback text if JSON is empty
 * @return string Formatted readable reason
 */
function formatRiskFactors($riskFactorsJson, $fallbackReason = '') {
    if (empty($riskFactorsJson)) {
        return !empty($fallbackReason) ? $fallbackReason : 'No risk details available';
    }
    
    $factors = json_decode($riskFactorsJson, true);
    if (!is_array($factors) || empty($factors)) {
        return !empty($fallbackReason) ? $fallbackReason : 'No risk details available';
    }
    
    $parts = [];
    
    // Format each factor
    if (isset($factors['attendance'])) {
        $att = $factors['attendance'];
        $parts[] = "Attendance: " . round($att['value'], 1) . "% (" . $att['status'] . ")";
    }
    
    if (isset($factors['marks'])) {
        $mrk = $factors['marks'];
        $parts[] = "Marks: " . round($mrk['value'], 1) . "% (" . $mrk['status'] . ")";
    }
    
    if (isset($factors['attempts'])) {
        $att = $factors['attempts'];
        $parts[] = "Attempts: " . $att['value'] . " (" . $att['status'] . ")";
    }
    
    if (isset($factors['fee'])) {
        $fee = $factors['fee'];
        $parts[] = "Fee: " . $fee['value'] . " (" . $fee['status'] . ")";
    }
    
    if (isset($factors['marks_decline'])) {
        $dec = $factors['marks_decline'];
        if ($dec['status'] !== 'SAFE') {
            $parts[] = "Marks Decline: " . round($dec['value'], 1) . "% (" . $dec['status'] . ")";
        }
    }
    
    return empty($parts) ? $fallbackReason : implode(", ", $parts);
}
?>
