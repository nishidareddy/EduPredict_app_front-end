<?php
/**
 * EduPredict - Mailer Helper
 * Handle Email and SMS notifications
 * Uses PHPMailer if available, falls back to PHP mail()
 */

// Check if PHPMailer is available
$phpmailerAvailable = file_exists(__DIR__ . '/src/PHPMailer.php');

// Global imports for PHPMailer
use PHPMailer\PHPMailer\PHPMailer;
use PHPMailer\PHPMailer\Exception;

if ($phpmailerAvailable) {
    require_once __DIR__ . '/src/Exception.php';
    require_once __DIR__ . '/src/PHPMailer.php';
    require_once __DIR__ . '/src/SMTP.php';
}

require_once __DIR__ . '/mail_config.php';

function getParentDetails($conn, $student_id) {
    if (empty($student_id)) return null;
    
    $stmt = $conn->prepare("SELECT name, email, parent_email, parent_phone FROM students WHERE student_id = ?");
    $stmt->bind_param("i", $student_id);
    $stmt->execute();
    return $stmt->get_result()->fetch_assoc();
}

/**
 * Send email - PHPMailer with Gmail SMTP, or fallback to PHP mail()
 */
function sendEmail($toEmail, $subject, $messageBody, $isHtml = false) {
    if (empty($toEmail)) {
        error_log("sendEmail: Empty email address");
        return false;
    }
    
    global $phpmailerAvailable;
    
    // Try PHPMailer first
    if ($phpmailerAvailable && class_exists('PHPMailer\PHPMailer\PHPMailer')) {
        try {
            $mail = new PHPMailer(true);
            
            $mail->isSMTP();
            $mail->Host       = MAIL_HOST;
            $mail->SMTPAuth   = true;
            $mail->Username   = MAIL_USER;
            $mail->Password   = MAIL_PASS;
            $mail->SMTPSecure = PHPMailer::ENCRYPTION_STARTTLS;
            $mail->Port       = MAIL_PORT;
            
            $mail->setFrom(MAIL_USER, "EduPredict Alerts");
            $mail->addAddress($toEmail);
            
            $mail->isHTML($isHtml);
            $mail->Subject = $subject;
            $mail->Body    = $messageBody;
            
            if (!$isHtml) {
                $mail->AltBody = $messageBody;
            }
            
            $mail->send();
            error_log("PHPMailer: Email sent successfully to: $toEmail");
            return true;
        } catch (Exception $e) {
            error_log("PHPMailer Error: " . $e->getMessage());
        }
    }
    
    // Fallback to PHP mail()
    error_log("sendEmail: Using PHP mail() fallback for $toEmail");
    $headers = "From: no-reply@edupredict.com\r\n";
    $headers .= "Reply-To: support@edupredict.com\r\n";
    if ($isHtml) {
        $headers .= "MIME-Version: 1.0\r\n";
        $headers .= "Content-type: text/html; charset=UTF-8\r\n";
    }
    $headers .= "X-Mailer: PHP/" . phpversion();
    
    $result = @mail($toEmail, $subject, $messageBody, $headers);
    error_log("PHP mail() result for $toEmail: " . ($result ? "success" : "failed"));
    return $result;
}

/**
 * Send notification to parent (Email + SMS)
 */
function sendParentNotification($conn, $student_id, $subject, $message) {
    $parent = getParentDetails($conn, $student_id);
    if (!$parent) {
        error_log("sendParentNotification: No parent found for student $student_id");
        return ['email' => false, 'sms' => false];
    }
    
    $to_email = $parent['parent_email'];
    $phone = $parent['parent_phone'];
    $student_name = $parent['name'];
    
    error_log("sendParentNotification: Student=$student_name, Email=$to_email, Phone=$phone");
    
    $html_message = "
    <div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;'>
        <h2 style='color: #1E88E5;'>EduPredict Alert</h2>
        <p>Dear Parent/Guardian,</p>
        <p>Regarding your ward <strong>$student_name</strong>:</p>
        <div style='background: #f5f5f5; padding: 15px; border-radius: 8px; margin: 15px 0;'>
            <p style='margin: 0;'>$message</p>
        </div>
        <p>Please contact the faculty or mentor for further guidance.</p>
        <hr style='border: none; border-top: 1px solid #ddd; margin: 20px 0;'>
        <p style='color: #666; font-size: 12px;'>This is an automated message from EduPredict System.</p>
    </div>
    ";
    
    $plain_message = "Dear Parent, Regarding your ward $student_name: $message - EduPredict Team";
    
    $email_sent = false;
    if (!empty($to_email)) {
        $email_sent = sendEmail($to_email, $subject, $html_message, true);
    }
    
    $sms_sent = false;
    if (!empty($phone)) {
        $clean_phone = preg_replace('/[^0-9]/', '', $phone);
        if (strlen($clean_phone) > 10) {
             $clean_phone = substr($clean_phone, -10);
        }
        $sms_sent = sendFast2SMS($clean_phone, $plain_message);
    }
    
    return ['email' => $email_sent, 'sms' => $sms_sent];
}

function sendStudentNotification($student_email, $student_name, $subject, $message) {
    if (empty($student_email)) return false;
    
    $html_message = "
    <div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;'>
        <h2 style='color: #1E88E5;'>EduPredict Notification</h2>
        <p>Dear $student_name,</p>
        <div style='background: #fff3cd; padding: 15px; border-radius: 8px; margin: 15px 0; border-left: 4px solid #ffc107;'>
            <p style='margin: 0;'>$message</p>
        </div>
        <p>Please contact your mentor for guidance and support.</p>
    </div>
    ";
    
    return sendEmail($student_email, $subject, $html_message, true);
}

function getMentorDetails($conn, $mentor_id) {
    if (empty($mentor_id)) return null;
    $stmt = $conn->prepare("SELECT name, email FROM users WHERE user_id = ?");
    $stmt->bind_param("i", $mentor_id);
    $stmt->execute();
    return $stmt->get_result()->fetch_assoc();
}

function sendMentorNotification($conn, $mentor_id, $subject, $message) {
    $mentor = getMentorDetails($conn, $mentor_id);
    if (!$mentor || empty($mentor['email'])) {
        error_log("sendMentorNotification: No valid email for mentor ID $mentor_id");
        return false;
    }
    
    $html_message = "
    <div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;'>
        <h2 style='color: #1E88E5;'>EduPredict Counselling Request</h2>
        <p>Dear " . htmlspecialchars($mentor['name']) . ",</p>
        <div style='background: #e3f2fd; padding: 15px; border-radius: 8px; margin: 15px 0; border-left: 4px solid #2196f3;'>
            <p style='margin: 0;'>$message</p>
        </div>
        <p>Please log in to the portal to review and schedule the session.</p>
        <p style='font-size: 12px; color: #888;'>This is an automated alert.</p>
    </div>
    ";
    
    return sendEmail($mentor['email'], $subject, $html_message, true);
}

function sendFast2SMS($numbers, $message) {
    $apiKey = "YOUR_FAST2SMS_API_KEY";
    $route = "q";
    
    $payload = [
        'route' => $route,
        'message' => $message,
        'language' => 'english',
        'flash' => 0,
        'numbers' => $numbers,
    ];

    $curl = curl_init();
    curl_setopt_array($curl, array(
      CURLOPT_URL => "https://www.fast2sms.com/dev/bulkV2",
      CURLOPT_RETURNTRANSFER => true,
      CURLOPT_TIMEOUT => 30,
      CURLOPT_SSL_VERIFYHOST => 0,
      CURLOPT_SSL_VERIFYPEER => 0,
      CURLOPT_CUSTOMREQUEST => "POST",
      CURLOPT_POSTFIELDS => json_encode($payload),
      CURLOPT_HTTPHEADER => array(
        "authorization: " . $apiKey,
        "Content-Type: application/json"
      ),
    ));

    $response = curl_exec($curl);
    $err = curl_error($curl);
    curl_close($curl);

    if ($err) {
        error_log("Fast2SMS Error: " . $err);
        return false;
    }
    error_log("Fast2SMS Response: " . $response);
    return true;
}
?>
