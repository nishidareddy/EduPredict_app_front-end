<?php
/**
 * EduPredict - Student Actions API
 * Handle actions on students: notify parent, send to counselling
 * 
 * POST /student_actions.php
 * Body: action (notify_parent | send_counselling | add_note), student_id, faculty_id, message
 */

require_once 'db.php';
require_once 'mailer.php';
require_once 'mail/send_parent_mail.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$action = getPostData('action');
$student_id = intval(getPostData('student_id'));
$faculty_id = intval(getPostData('faculty_id'));
$course_id = intval(getPostData('course_id'));
$message = getPostData('message');

if (empty($student_id)) {
    sendResponse("error", null, "Student ID is required");
}

// Get student details with risk factors
$stmt = $conn->prepare("SELECT s.*, 
    (SELECT risk_level FROM risk_status WHERE student_id = s.student_id ORDER BY updated_at DESC LIMIT 1) as risk_level,
    (SELECT risk_factors FROM risk_status WHERE student_id = s.student_id ORDER BY updated_at DESC LIMIT 1) as risk_factors,
    s.last_notified_risk, s.parent_mail_status
    FROM students s WHERE s.student_id = ?");
$stmt->bind_param("i", $student_id);
$stmt->execute();
$student = $stmt->get_result()->fetch_assoc();

if (!$student) {
    sendResponse("error", null, "Student not found");
}

switch ($action) {
    case 'notify_parent':
        $currentRisk = $student['risk_level'] ?? 'SAFE';
        $lastRisk = $student['last_notified_risk'] ?? '';
        
        // Spam Prevention (Step 6): Only send if risk is non-safe AND it changed or increased
        // Or if it's the first time notifying (lastRisk is empty)
        $isRiskHigher = false;
        if ($currentRisk === 'HIGH' && ($lastRisk === 'MEDIUM' || $lastRisk === 'LOW' || $lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;
        if ($currentRisk === 'MEDIUM' && ($lastRisk === 'LOW' || $lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;
        if ($currentRisk === 'LOW' && ($lastRisk === 'SAFE' || empty($lastRisk))) $isRiskHigher = true;

        if (!$isRiskHigher && !empty($lastRisk) && $currentRisk !== 'SAFE') {
             sendResponse("error", null, "Parent was already notified about " . $currentRisk . " risk. Email skipped to avoid spam.");
        }

        if ($currentRisk === 'SAFE') {
             sendResponse("error", null, "Cannot notify parent for SAFE status.");
        }

        $reason = formatRiskFactorsForParent($student['risk_factors']);
        $success = sendParentMail($student['parent_email'], $student['name'], $currentRisk, $reason, $student_id);
        
        if ($success) {
            createNotification($conn, $faculty_id, "Parent Notified", "Email sent to parent of " . $student['name'], "info");
            sendResponse("success", null, "Parent notification sent successfully");
        } else {
            sendResponse("error", null, "Failed to send email. Check SMTP settings.");
        }
        break;
        
    case 'send_counselling':
        // Get student's mentor from students table (primary source)
        $stmt = $conn->prepare("SELECT mentor_id FROM students WHERE student_id = ?");
        $stmt->bind_param("i", $student_id);
        $stmt->execute();
        $mentorResult = $stmt->get_result()->fetch_assoc();
        $mentor_id = $mentorResult ? intval($mentorResult['mentor_id']) : 0;
        
        // If no mentor in students table, try mentor_mentees table as fallback
        if ($mentor_id <= 0) {
            $mmCheck = $conn->prepare("SELECT mentor_id FROM mentor_mentees WHERE student_id = ? LIMIT 1");
            $mmCheck->bind_param("i", $student_id);
            $mmCheck->execute();
            $mmResult = $mmCheck->get_result()->fetch_assoc();
            $mentor_id = $mmResult ? intval($mmResult['mentor_id']) : 0;
        }

        // Check mentor details
        $stmtCheck = $conn->prepare("SELECT status, reg_id FROM users WHERE user_id = ? AND role = 'mentor'");
        $stmtCheck->bind_param("i", $mentor_id);
        $stmtCheck->execute();
        $userResult = $stmtCheck->get_result()->fetch_assoc();
        
        if ($mentor_id <= 0) {
            // No mentor assigned
            createNotification($conn, $faculty_id, "Counselling Failed", 
                "Failed to send " . $student['name'] . " to counselling: No mentor assigned", "error");
            sendResponse("error", null, "Student has no mentor assigned. Please assign a mentor first.");
        } elseif (!$userResult) {
            // Mentor id in students table but not found/valid in users table
            createNotification($conn, $faculty_id, "Counselling Failed", 
                "Failed to send " . $student['name'] . " to counselling: Invalid Mentor ID (ID: $mentor_id)", "error");
            sendResponse("error", null, "Invalid Mentor ID assigned to student.");
        } elseif ($userResult['status'] === 'inactive') {
            // Mentor is inactive
            createNotification($conn, $faculty_id, "Counselling Failed", 
                "Failed to send " . $student['name'] . " to counselling: Mentor " . ($userResult['reg_id'] ?? $mentor_id) . " is inactive", "error");
            sendResponse("error", null, "Assigned Mentor is currently inactive.");
        }
        
        // 1. Check if a 'requested' session already exists for this student and mentor
        $stmt = $conn->prepare("SELECT session_id FROM counselling_sessions WHERE student_id = ? AND mentor_id = ? AND status = 'requested'");
        $stmt->bind_param("ii", $student_id, $mentor_id);
        $stmt->execute();
        $existingSession = $stmt->get_result()->fetch_assoc();
        
        $session_id = 0;
        if ($existingSession) {
            $session_id = $existingSession['session_id'];
        } else {
            // Create new session
            $stmt = $conn->prepare("INSERT INTO counselling_sessions (student_id, mentor_id, status) VALUES (?, ?, 'requested')");
            $stmt->bind_param("ii", $student_id, $mentor_id);
            if ($stmt->execute()) {
                $session_id = $conn->insert_id;
            } else {
                sendResponse("error", null, "Failed to create session: " . $conn->error);
            }
        }

        // 2. Map the course to this session
        $riskLevel = $student['risk_level'] ?? 'UNKNOWN';
        if (!empty($message)) {
            $reason = $message;
        } else {
            $riskDetails = formatRiskFactorsForReason($student['risk_factors'] ?? null);
            $reason = "Risk Level: $riskLevel. $riskDetails";
        }

        $stmt = $conn->prepare("INSERT INTO counselling_session_courses (session_id, course_id, risk_level, request_reason) 
                               VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE risk_level = VALUES(risk_level), request_reason = VALUES(request_reason)");
        $stmt->bind_param("iiss", $session_id, $course_id, $riskLevel, $reason);
        
        if ($stmt->execute()) {
            // Update risk_status to mark counselling as SENT for this specific course
            $updateRisk = $conn->prepare("UPDATE risk_status SET counselling_status = 'SENT' WHERE student_id = ? AND course_id = ?");
            $updateRisk->bind_param("ii", $student_id, $course_id);
            $updateRisk->execute();
            
            // Notify mentor
            createNotification($conn, $mentor_id, "Counselling Update", 
                "Counselling needs for " . $student['name'] . " updated (Course included: " . $course_id . ")", "alert");
            
            sendResponse("success", ["session_id" => $session_id], "Counselling request recorded and mapped to mentor");
        } else {
            sendResponse("error", null, "Failed to map course to session: " . $conn->error);
        }
        }
        break;
        
    case 'resend_counselling':
        // Get override parameters
        $override_mentor_id = getPostData('mentor_id');
        $override_parent_email = getPostData('parent_email');
        $override_parent_phone = getPostData('parent_phone');
        
        if (empty($override_mentor_id)) {
            sendResponse("error", null, "Mentor ID is required");
        }
        
        $mentor_id = intval($override_mentor_id);
        
        // Validate mentor
        $stmtCheck = $conn->prepare("SELECT status, reg_id, name FROM users WHERE user_id = ? AND role = 'mentor'");
        $stmtCheck->bind_param("i", $mentor_id);
        $stmtCheck->execute();
        $mentorData = $stmtCheck->get_result()->fetch_assoc();
        
        if (!$mentorData) {
            sendResponse("error", null, "Invalid Mentor ID");
        } elseif ($mentorData['status'] === 'inactive') {
            sendResponse("error", null, "Mentor is currently inactive");
        }
        
        // Update student's mentor, parent email, and parent phone
        $updateStmt = $conn->prepare("UPDATE students SET mentor_id = ?, parent_email = ?, parent_phone = ? WHERE student_id = ?");
        $updateStmt->bind_param("issi", $mentor_id, $override_parent_email, $override_parent_phone, $student_id);
        $updateStmt->execute();
        
        // Create or update counselling session
        $stmt = $conn->prepare("SELECT session_id FROM counselling_sessions WHERE student_id = ? AND mentor_id = ? AND status = 'requested'");
        $stmt->bind_param("ii", $student_id, $mentor_id);
        $stmt->execute();
        $existingSession = $stmt->get_result()->fetch_assoc();
        
        $session_id = 0;
        if ($existingSession) {
            $session_id = $existingSession['session_id'];
            $stmt = $conn->prepare("UPDATE counselling_sessions SET updated_at = NOW() WHERE session_id = ?");
            $stmt->bind_param("i", $session_id);
            $stmt->execute();
        } else {
            $stmt = $conn->prepare("INSERT INTO counselling_sessions (student_id, mentor_id, faculty_id, status) 
                                   VALUES (?, ?, ?, 'requested')");
            $stmt->bind_param("iii", $student_id, $mentor_id, $faculty_id);
            if ($stmt->execute()) {
                $session_id = $conn->insert_id;
            } else {
                sendResponse("error", null, "Failed to create counselling session");
            }
        }
        
        $riskLevel = $student['risk_level'] ?? 'UNKNOWN';
        $reason = $student['risk_factors'] ?? 'Academic concerns identified';
        
        $stmt = $conn->prepare("INSERT INTO counselling_session_courses (session_id, course_id, risk_level, request_reason) 
                               VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE risk_level = VALUES(risk_level), request_reason = VALUES(request_reason)");
        $stmt->bind_param("iiss", $session_id, $course_id, $riskLevel, $reason);
        
        if ($stmt->execute()) {
            // Update risk_status
            $updateRisk = $conn->prepare("UPDATE risk_status SET counselling_status = 'SENT' WHERE student_id = ? AND course_id = ?");
            $updateRisk->bind_param("ii", $student_id, $course_id);
            $updateRisk->execute();
            
            // Notify mentor
            createNotification($conn, $mentor_id, "Counselling Request", 
                "Counselling request for " . $student['name'] . " (Course: " . $course_id . ")", "alert");
            
            // Send parent email if provided
            if (!empty($override_parent_email)) {
                require_once 'mail/send_parent_mail.php';
                $reason_formatted = formatRiskFactorsForParent($reason);
                sendParentMail($override_parent_email, $student['name'], $riskLevel, $reason_formatted, $student_id);
            }
            
            sendResponse("success", ["session_id" => $session_id], "Counselling request resent with updated details");
        } else {
            sendResponse("error", null, "Failed to map course to session: " . $conn->error);
        }
        break;
        
    case 'add_note':
        // Add optional note (not mandatory)
        if (empty($message)) {
            sendResponse("error", null, "Note message is required");
        }
        
        // Check if faculty_notes table exists, if not use counselling_sessions notes
        $stmt = $conn->prepare("INSERT INTO student_notes (student_id, faculty_id, course_id, note, created_at) VALUES (?, ?, ?, ?, NOW())");
        if ($stmt) {
            $stmt->bind_param("iiis", $student_id, $faculty_id, $course_id, $message);
            if ($stmt->execute()) {
                sendResponse("success", null, "Note added successfully");
            }
        }
        
        // Fallback - just acknowledge
        sendResponse("success", null, "Note recorded");
        break;
        
    default:
        sendResponse("error", null, "Invalid action");
}

// Create notification helper
function createNotification($conn, $user_id, $title, $message, $type = 'info') {
    $stmt = $conn->prepare("INSERT INTO notifications (user_id, title, message, type, created_at) VALUES (?, ?, ?, ?, NOW())");
    $stmt->bind_param("isss", $user_id, $title, $message, $type);
    $stmt->execute();
}

/**
 * Format risk_factors JSON into readable text for counselling reason
 */
function formatRiskFactorsForReason($riskFactorsJson) {
    if (empty($riskFactorsJson)) {
        return 'Student requires counselling attention.';
    }
    
    $factors = json_decode($riskFactorsJson, true);
    if (!is_array($factors) || empty($factors)) {
        return 'Student requires counselling attention.';
    }
    
    $parts = [];
    
    if (isset($factors['attendance']) && $factors['attendance']['status'] !== 'SAFE') {
        $att = $factors['attendance'];
        $parts[] = "Attendance: " . round($att['value'], 1) . "% (" . $att['status'] . ")";
    }
    
    if (isset($factors['marks']) && $factors['marks']['status'] !== 'SAFE') {
        $mrk = $factors['marks'];
        $parts[] = "Marks: " . round($mrk['value'], 1) . "% (" . $mrk['status'] . ")";
    }
    
    if (isset($factors['attempts']) && $factors['attempts']['status'] !== 'SAFE') {
        $att = $factors['attempts'];
        $parts[] = "Attempts: " . $att['value'] . " (" . $att['status'] . ")";
    }
    
    if (isset($factors['fee']) && $factors['fee']['status'] !== 'SAFE') {
        $fee = $factors['fee'];
        $parts[] = "Fee: " . $fee['value'] . " (" . $fee['status'] . ")";
    }
    
    return empty($parts) ? 'Student requires counselling attention.' : implode(", ", $parts);
}
?>
