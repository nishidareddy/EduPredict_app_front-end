<?php
/**
 * EduPredict - Advanced Risk Analysis API
 * Triggers risk calculation for all students in a course
 * with dynamic weightage based on available data
 * 
 * POST /run_analysis.php - course_id required
 */

require_once 'db.php';
require_once 'risk_engine.php';
require_once 'mailer.php'; // Include legacy mailer
require_once 'mail/send_parent_mail.php'; // Include new PHPMailer logic

// Increase execution time for large classes and email sending
set_time_limit(300);

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = getPostData('course_id');

if (empty($course_id)) {
    sendResponse("error", null, "Course ID is required");
}

// Instantiate Risk Engine
$engine = new RiskEngine($conn);
$RISK_RULES = $engine->rules; // Keep for backward compatibility in some parts if needed

// Get Faculty ID and Slot for the course
$facStmt = $conn->prepare("SELECT faculty_id, slot FROM courses WHERE course_id = ?");
$facStmt->bind_param("i", $course_id);
$facStmt->execute();
$facRes = $facStmt->get_result();
$faculty_id = 0;
$course_slot = '';

if ($facRes->num_rows > 0) {
    $courseRow = $facRes->fetch_assoc();
    $faculty_id = $courseRow['faculty_id'];
    $course_slot = $courseRow['slot'] ?? '';
}

// --- DYNAMIC DATA AVAILABILITY CHECK ---
// We check if "valid" data exists in columns to decide which factors to use.
// We treat MAX(value) > 0 as "Data Exists".
$statsStmt = $conn->prepare("
    SELECT 
        MAX(attendance) as max_att,
        MAX(marks) as max_marks,
        MAX(attempts) as max_attempts,
        MIN(fee_paid) as has_unpaid
    FROM academic_records 
    WHERE course_id = ?
");
$statsStmt->bind_param("i", $course_id);
$statsStmt->execute();
$stats = $statsStmt->get_result()->fetch_assoc();

$hasAcademicData = ($stats['max_att'] !== null || $stats['max_marks'] !== null);
$useAttendance = ($stats['max_att'] !== null); 
$useMarks = ($stats['max_marks'] !== null);
$useAttempts = ($stats['max_attempts'] > 1); // Arrears exist
$useFee = ($stats['has_unpaid'] !== null); // Use fee if column exists
// If "fee_paid" is all 1 (default), we can ignore OR include (everyone gets Safe). 
// Let's rely on "unpaid existence" to activate strict fee weighting? 
// No, better: If we have STUDENTS, we technically have "Fee Status". But let's check if attempts > 0.

/* STRICT CHECK FIX: Allow analysis even if partial data exists */
/* REMOVED BLOCKER: Allow execution even if only Student List is present. Everyone will be SAFE (0 score). */
if (!$useAttendance && !$useMarks) {
    // Proceed, but log/warn if needed. 
    // Weights will be all 0, resulting in SAFE status for everyone.
}

// Determine Weights dynamically using Engine
$weights = $engine->calculateDynamicWeights($useAttendance, $useMarks, $useAttempts, $useFee);

// Get all students in the course
$query = "
    SELECT DISTINCT s.student_id, s.reg_no, s.name, s.email, s.phone, s.parent_email, s.parent_phone, s.mentor_id,
           s.last_notified_risk,
           ar.attendance, ar.marks, ar.attempts, ar.fee_paid,
           u.name as mentor_name, u.email as mentor_email
    FROM students s
    JOIN course_students cs ON s.student_id = cs.student_id
    LEFT JOIN academic_records ar ON s.student_id = ar.student_id AND ar.course_id = ?
    LEFT JOIN users u ON s.mentor_id = u.user_id
    WHERE cs.course_id = ?
";

$stmt = $conn->prepare($query);
$stmt->bind_param("ii", $course_id, $course_id);
$stmt->execute();
$students = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);

$updated = 0;
$errors = [];
$atRiskStudents = [];

// --- HISTORY TRACKING: START NEW ANALYSIS CYCLE ---
$analysis_id = 0;
// Only creating history if we have valid data
$ah_stmt = $conn->prepare("INSERT INTO analysis_history (course_id, created_at) VALUES (?, NOW())");
$ah_stmt->bind_param("i", $course_id);
if ($ah_stmt->execute()) {
    $analysis_id = $ah_stmt->insert_id;
} else {
    // If migration missing, this fails. Log it.
    error_log("Analysis History Insert Failed: " . $conn->error);
}

// Get Faculty settings once to avoid repeated queries in loop
$facSettings = $conn->query("SELECT auto_counselling, auto_parent_notification FROM users WHERE user_id = $faculty_id");
$faculty_config = $facSettings ? $facSettings->fetch_assoc() : ['auto_counselling' => 0, 'auto_parent_notification' => 0];

// Variables for Class Level Averages
$total_attendance = 0;
$total_marks = 0;
$student_count_att = 0;
$student_count_marks = 0;

foreach ($students as $student) {
    try {
        // Calculate Averages (Only if data exists)
    if ($student['attendance'] !== null) {
        $total_attendance += floatval($student['attendance']);
        $student_count_att++;
    }
    if ($student['marks'] !== null) {
        $total_marks += floatval($student['marks']);
        $student_count_marks++;
    }
    
    $att = floatval($student['attendance'] ?? 0);
    $mrk = floatval($student['marks'] ?? 0);

    $riskResult = $engine->calculateRisk($att, $mrk, intval($student['attempts'] ?? 0), intval($student['fee_paid'] ?? 1), $weights);
    $risk_level = $riskResult['level'];
    $risk_score = $riskResult['score'];
    $risk_factors = json_encode($riskResult['factors']);
    
    // INSERT NEW SNAPSHOT
    $stmt = $conn->prepare("
        INSERT INTO risk_status 
        (student_id, course_id, risk_level, risk_score, risk_factors, analysis_id, snapshot_attendance, snapshot_marks, updated_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())
        ON DUPLICATE KEY UPDATE
        risk_level = VALUES(risk_level),
        risk_score = VALUES(risk_score),
        risk_factors = VALUES(risk_factors),
        analysis_id = VALUES(analysis_id),
        snapshot_attendance = VALUES(snapshot_attendance),
        snapshot_marks = VALUES(snapshot_marks),
        updated_at = NOW()
    ");
    $snapshot_att = $student['attendance'] ?? 0;
    $snapshot_mrk = $student['marks'] ?? 0;
    
    $stmt->bind_param("iisdsidd", 
        $student['student_id'], 
        $course_id, 
        $risk_level, 
        $risk_score, 
        $risk_factors, 
        $analysis_id,
        $snapshot_att,
        $snapshot_mrk
    );
    
    if ($stmt->execute()) {
        $updated++;
        
        // Auto-Counselling Logic
        if (($risk_level === 'HIGH' || $risk_level === 'MEDIUM') && !empty($student['mentor_id'])) {
            // 1. Auto-Counselling
            if (($faculty_config['auto_counselling'] ?? 0) == 1) {
                try {
                    createCounsellingSession($conn, $student, $course_id, $risk_level, $faculty_id, $course_slot);
                } catch (Throwable $e) {
                    error_log("Auto-Counselling failed for student " . $student['student_id'] . ": " . $e->getMessage());
                }
            }
            
            // 2. Auto-Parent Notification
            if (($faculty_config['auto_parent_notification'] ?? 0) == 1 && !empty($student['parent_email'])) {
                $lastRisk = $student['last_notified_risk'] ?? '';
                $shouldNotify = false;
                
                if ($risk_level === 'HIGH') {
                    $shouldNotify = true;
                } else {
                    $riskPriority = ['SAFE' => 0, 'LOW' => 1, 'MEDIUM' => 2, 'HIGH' => 3, '' => 0];
                    $currentPrio = $riskPriority[$risk_level] ?? 0;
                    $lastPrio = $riskPriority[$lastRisk] ?? 0;
                    if ($currentPrio > $lastPrio && $currentPrio >= 1) $shouldNotify = true;
                }
                
                if ($shouldNotify) {
                    try {
                        $reason = formatRiskFactorsForParent($risk_factors);
                        sendParentMail($student['parent_email'], $student['name'], $risk_level, $reason, $student['student_id']);
                    } catch (Throwable $e) {
                        error_log("Parent Notification failed for student " . $student['student_id'] . ": " . $e->getMessage());
                    }
                }
            }
        }
    }
    } catch (Throwable $innerEx) {
        error_log("Error processing risk for student " . ($student['reg_no'] ?? 'Unknown') . ": " . $innerEx->getMessage());
        $errors[] = "Error processing student " . ($student['reg_no'] ?? 'ID ' . $student['student_id']);
    }
}

// Update Analysis History with Averages
if ($analysis_id > 0) {
    $avg_att = ($student_count_att > 0) ? ($total_attendance / $student_count_att) : 0;
    $avg_mrk = ($student_count_marks > 0) ? ($total_marks / $student_count_marks) : 0;
    
    $upStmt = $conn->prepare("UPDATE analysis_history SET total_students = ?, avg_attendance = ?, avg_marks = ? WHERE analysis_id = ?");
    $total_processed = count($students);
    $upStmt->bind_param("iddi", $total_processed, $avg_att, $avg_mrk, $analysis_id);
    $upStmt->execute();
}

sendResponse("success", [
    "updated" => $updated,
    "total" => count($students),
    "analysis_id" => $analysis_id,
    "weights_used" => $weights
], "Risk analysis completed.");

/**
 * REMOVED LOCAL RISK CALCULATION FUNCTIONS
 * Centralized logic is now in RiskEngine class
 */

/**
 * REMOVED LOCAL RISK CALCULATION FUNCTIONS
 * Centralized logic is now in RiskEngine class
 */

/**
 * Create counselling session (Same as before)
 */
function createCounsellingSession($conn, $student, $course_id, $risk_level, $faculty_id, $course_slot = '') {
    $result = ['success' => false, 'status' => 'not_sent', 'reason' => ''];
    $student_id = $student['student_id'];
    $mentor_id = $student['mentor_id'] ?? null;
    
    if (empty($mentor_id)) {
        createNotificationLocal($conn, $faculty_id, "Auto-Counselling Failed", 
            "Failed to auto-request counselling for " . $student['name'] . ": No mentor assigned", "error");
        return $result;
    }

    try {
        // Check mentor details
        $stmtCheck = $conn->prepare("SELECT status, reg_id FROM users WHERE user_id = ? AND role = 'mentor'");
        $stmtCheck->bind_param("i", $mentor_id);
        $stmtCheck->execute();
        $userResult = $stmtCheck->get_result()->fetch_assoc();

        if (!$userResult) {
            createNotificationLocal($conn, $faculty_id, "Auto-Counselling Failed", 
                "Failed to auto-request counselling for " . $student['name'] . ": Invalid Mentor ID ($mentor_id)", "error");
            return $result;
        } elseif ($userResult['status'] === 'inactive') {
            createNotificationLocal($conn, $faculty_id, "Auto-Counselling Failed", 
                "Failed to auto-request counselling for " . $student['name'] . ": Mentor " . ($userResult['reg_id'] ?? $mentor_id) . " is inactive", "error");
            return $result;
        }

        // 1. Check if a 'requested' session already exists for this student and mentor
        $stmt = $conn->prepare("SELECT session_id FROM counselling_sessions WHERE student_id = ? AND mentor_id = ? AND status = 'requested' LIMIT 1");
        $stmt->bind_param("ii", $student_id, $mentor_id);
        $stmt->execute();
        $existing = $stmt->get_result()->fetch_assoc();
        
        $session_id = 0;
        $new_session = false;
        
        if ($existing) {
            $session_id = $existing['session_id'];
        } else {
            // Create new session
            $reason = "Student identified as $risk_level risk";
            $stmt = $conn->prepare("INSERT INTO counselling_sessions (student_id, mentor_id, status, request_reason) VALUES (?, ?, 'requested', ?)");
            $stmt->bind_param("iis", $student_id, $mentor_id, $reason);
            if ($stmt->execute()) {
                $session_id = $conn->insert_id;
                $new_session = true;
            }
        }
        
        if ($session_id > 0) {
            // 2. Add course to mapping (or update risk level if exists)
            $stmt = $conn->prepare("INSERT INTO counselling_session_courses (session_id, course_id, risk_level, request_reason) 
                                   VALUES (?, ?, ?, ?) 
                                   ON DUPLICATE KEY UPDATE risk_level = VALUES(risk_level), request_reason = VALUES(request_reason)");
            $reason = "Auto-triggered $risk_level risk during analysis";
            $stmt->bind_param("iiss", $session_id, $course_id, $risk_level, $reason);
            $stmt->execute();
            
            // 3. Update risk_status to SENT
            $stmt = $conn->prepare("UPDATE risk_status SET counselling_status = 'SENT' WHERE student_id = ? AND course_id = ?");
            $stmt->bind_param("ii", $student_id, $course_id);
            $stmt->execute();

            if ($new_session) {
                // Notifications
                $notif = $conn->prepare("INSERT INTO notifications (user_id, title, message, type) VALUES (?, ?, ?, 'alert')");
                $title = "New Counselling Request";
                $msg = "Student " . $student['name'] . " requires counselling (Grouped)";
                $notif->bind_param("iss", $mentor_id, $title, $msg);
                $notif->execute();
                
                require_once 'mailer.php';
                sendMentorNotification($conn, $mentor_id, $title, $msg);
            }
            
            $result['success'] = true;
            $result['status'] = 'sent';
            return $result;
        }
        
        return $result;
    } catch (Exception $e) {
        $result['reason'] = $e->getMessage();
        return $result;
    }
}

function createNotificationLocal($conn, $user_id, $title, $message, $type = 'info') {
    $stmt = $conn->prepare("INSERT INTO notifications (user_id, title, message, type) VALUES (?, ?, ?, ?)");
    $stmt->bind_param("isss", $user_id, $title, $message, $type);
    $stmt->execute();
}
?>
