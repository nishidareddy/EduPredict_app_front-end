<?php
/**
 * EduPredict - send_parent_mail.php
 * Path: /edupredict_backend/mail/send_parent_mail.php
 */
use PHPMailer\PHPMailer\PHPMailer;
use PHPMailer\PHPMailer\Exception;

require_once __DIR__ . '/PHPMailer/src/Exception.php';
require_once __DIR__ . '/PHPMailer/src/PHPMailer.php';
require_once __DIR__ . '/PHPMailer/src/SMTP.php';
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/../db.php';

/**
 * Send email to parents using PHPMailer
 */
function sendParentMail($parentEmail, $studentName, $riskLevel, $reason, $studentId = 0) {
    global $conn;
    
    $mail = new PHPMailer(true);

    try {
        // SMTP setup
        $mail->isSMTP();
        $mail->Host       = SMTP_HOST;
        $mail->SMTPAuth   = true;
        $mail->Username   = SMTP_USER;
        $mail->Password   = SMTP_PASS;
        $mail->SMTPSecure = PHPMailer::ENCRYPTION_STARTTLS;
        $mail->Port       = SMTP_PORT;

        // Email headers
        $mail->setFrom(SMTP_USER, FROM_NAME);
        $mail->addAddress($parentEmail);

        // Email content
        $mail->isHTML(true);
        $mail->Subject = "Important: Student Counselling Alert - $studentName";

        $mail->Body = "
        <div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; border: 1px solid #eee; border-radius: 10px; padding: 20px;'>
            <h2 style='color: #1E88E5;'>EduPredict Alert</h2>
            <p>Dear Parent,</p>
            <p>This is to inform you that your ward <b>$studentName</b> has been identified under 
            <b style='color:red;'>$riskLevel Risk</b>.</p>
            <p><b>Reason:</b> $reason</p>
            <p>We request your cooperation for a counselling session to support your child.</p>
            <p>Regards,<br>Student Support Team</p>
            <hr style='border: none; border-top: 1px solid #eee;'>
            <p style='font-size: 11px; color: #999;'>This is an automated message from the EduPredict System.</p>
        </div>
        ";

        $mail->send();
        
        // Update database - Use student_id to avoid updating siblings incorrectly
        if ($conn && $studentId > 0) {
            $stmt = $conn->prepare("UPDATE students SET parent_mail_status = 'sent', parent_mail_sent_at = NOW(), last_notified_risk = ? WHERE student_id = ?");
            $stmt->bind_param("si", $riskLevel, $studentId);
            $stmt->execute();
        } elseif ($conn) {
            // Fallback to email if no id provided, but this is less precise
            $stmt = $conn->prepare("UPDATE students SET parent_mail_status = 'sent', parent_mail_sent_at = NOW(), last_notified_risk = ? WHERE parent_email = ?");
            $stmt->bind_param("ss", $riskLevel, $parentEmail);
            $stmt->execute();
        }
        
        return true;

    } catch (Exception $e) {
        error_log("PHPMailer Error: " . $mail->ErrorInfo);
        return false;
    }
}

// Logic to format risk reasons (Helper)
function formatRiskFactorsForParent($json) {
    if (empty($json) || $json == 'null') return "Standard academic review required.";
    $factors = json_decode($json, true);
    if (!is_array($factors)) return "Standard academic review required.";
    
    $parts = [];
    if (isset($factors['attendance']) && $factors['attendance']['status'] !== 'SAFE') {
        $parts[] = "Attendance: " . $factors['attendance']['value'] . "%";
    }
    if (isset($factors['marks']) && $factors['marks']['status'] !== 'SAFE') {
        $parts[] = "Marks: " . $factors['marks']['value'] . "%";
    }
    if (isset($factors['attempts']) && $factors['attempts']['status'] !== 'SAFE') {
        $parts[] = "Course Attempts: " . $factors['attempts']['value'];
    }
    
    return empty($parts) ? "Academic attention required." : implode(", ", $parts);
}

// Handle Direct API Call (Step 8)
if (basename($_SERVER['PHP_SELF']) == 'send_parent_mail.php') {
    $student_id = isset($_POST['student_id']) ? intval($_POST['student_id']) : 0;
    if ($student_id > 0) {
        $stmt = $conn->prepare("SELECT s.name, s.parent_email, rs.risk_level, rs.risk_factors 
                               FROM students s 
                               LEFT JOIN risk_status rs ON s.student_id = rs.student_id 
                               WHERE s.student_id = ? ORDER BY rs.risk_id DESC LIMIT 1");
        $stmt->bind_param("i", $student_id);
        $stmt->execute();
        $student = $stmt->get_result()->fetch_assoc();
        
        if ($student && !empty($student['parent_email'])) {
            $reason = formatRiskFactorsForParent($student['risk_factors']);
            $success = sendParentMail($student['parent_email'], $student['name'], $student['risk_level'], $reason, $student_id);
            echo json_encode(["status" => $success ? "success" : "error", "message" => $success ? "Email sent" : "Failed to send email"]);
        } else {
            echo json_encode(["status" => "error", "message" => "Student or parent email not found"]);
        }
    } else {
        echo json_encode(["status" => "error", "message" => "Invalid Student ID"]);
    }
}
