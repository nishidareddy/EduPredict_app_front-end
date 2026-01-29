<?php
/**
 * EduPredict - Risk Rules Configuration API
 * Manage risk analysis rules and weightages
 * 
 * GET /risk_rules.php - Fetch current configuration
 * POST /risk_rules.php - Update configuration (admin only)
 */

require_once 'db.php';

header('Content-Type: application/json');

$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'GET') {
    // Fetch current risk rules configuration
    $query = "SELECT * FROM risk_rules_config WHERE config_id = 1";
    $result = $conn->query($query);
    
    if ($result && $result->num_rows > 0) {
        $config = $result->fetch_assoc();
        sendResponse("success", $config, "Risk rules fetched successfully");
    } else {
        sendResponse("error", null, "Risk rules not found. Please run database migration.");
    }
    
} else if ($method === 'POST') {
    // Update risk rules configuration (admin only)
    $user_id = getPostData('user_id');
    
    // Verify admin role
    $stmt = $conn->prepare("SELECT role FROM users WHERE user_id = ?");
    $stmt->bind_param("i", $user_id);
    $stmt->execute();
    $user = $stmt->get_result()->fetch_assoc();
    
    if (!$user || $user['role'] !== 'admin') {
        sendResponse("error", null, "Unauthorized. Admin access required.");
    }
    
    // Get all parameters
    $att_safe_min = floatval(getPostData('att_safe_min'));
    $att_low_min = floatval(getPostData('att_low_min'));
    $att_low_max = floatval(getPostData('att_low_max'));
    $att_med_min = floatval(getPostData('att_med_min'));
    $att_med_max = floatval(getPostData('att_med_max'));
    
    $marks_safe_min = floatval(getPostData('marks_safe_min'));
    $marks_low_min = floatval(getPostData('marks_low_min'));
    $marks_low_max = floatval(getPostData('marks_low_max'));
    $marks_med_min = floatval(getPostData('marks_med_min'));
    $marks_med_max = floatval(getPostData('marks_med_max'));
    
    $attempts_safe = intval(getPostData('attempts_safe'));
    $attempts_low = intval(getPostData('attempts_low'));
    $attempts_med = intval(getPostData('attempts_med'));
    
    $fee_paid_score = floatval(getPostData('fee_paid_score'));
    $fee_unpaid_score = floatval(getPostData('fee_unpaid_score'));
    
    $weight_all_att = intval(getPostData('weight_all_att'));
    $weight_all_marks = intval(getPostData('weight_all_marks'));
    $weight_all_attempts = intval(getPostData('weight_all_attempts'));
    $weight_all_fee = intval(getPostData('weight_all_fee'));
    
    $weight_am_att = intval(getPostData('weight_am_att'));
    $weight_am_marks = intval(getPostData('weight_am_marks'));
    
    $weight_aa_att = intval(getPostData('weight_aa_att'));
    $weight_aa_attempts = intval(getPostData('weight_aa_attempts'));
    
    $weight_att_only = intval(getPostData('weight_att_only'));
    $weight_marks_only = intval(getPostData('weight_marks_only'));
    
    $score_safe_max = floatval(getPostData('score_safe_max'));
    $score_low_min = floatval(getPostData('score_low_min'));
    $score_low_max = floatval(getPostData('score_low_max'));
    $score_med_min = floatval(getPostData('score_med_min'));
    $score_med_max = floatval(getPostData('score_med_max'));
    $score_high_min = floatval(getPostData('score_high_min'));
    
    // Validation: Weightages must sum to 100
    if ($weight_all_att + $weight_all_marks + $weight_all_attempts + $weight_all_fee != 100) {
        sendResponse("error", null, "All data weightages must sum to 100");
    }
    if ($weight_am_att + $weight_am_marks != 100) {
        sendResponse("error", null, "Attendance+Marks weightages must sum to 100");
    }
    if ($weight_aa_att + $weight_aa_attempts != 100) {
        sendResponse("error", null, "Attendance+Attempts weightages must sum to 100");
    }
    
    // Update database
    $stmt = $conn->prepare("
        UPDATE risk_rules_config SET
            att_safe_min = ?, att_low_min = ?, att_low_max = ?, att_med_min = ?, att_med_max = ?,
            marks_safe_min = ?, marks_low_min = ?, marks_low_max = ?, marks_med_min = ?, marks_med_max = ?,
            attempts_safe = ?, attempts_low = ?, attempts_med = ?,
            fee_paid_score = ?, fee_unpaid_score = ?,
            weight_all_att = ?, weight_all_marks = ?, weight_all_attempts = ?, weight_all_fee = ?,
            weight_am_att = ?, weight_am_marks = ?,
            weight_aa_att = ?, weight_aa_attempts = ?,
            weight_att_only = ?, weight_marks_only = ?,
            score_safe_max = ?, score_low_min = ?, score_low_max = ?, score_med_min = ?, score_med_max = ?, score_high_min = ?,
            updated_by = ?, updated_at = NOW()
        WHERE config_id = 1
    ");
    
    $stmt->bind_param(
        "ddddddddddiiidd" . // attendance, marks, attempts, fee
        "iiii" .             // weight_all
        "ii" .               // weight_am
        "ii" .               // weight_aa
        "ii" .               // weight_only
        "dddddd" .           // scores
        "i",                 // updated_by
        $att_safe_min, $att_low_min, $att_low_max, $att_med_min, $att_med_max,
        $marks_safe_min, $marks_low_min, $marks_low_max, $marks_med_min, $marks_med_max,
        $attempts_safe, $attempts_low, $attempts_med,
        $fee_paid_score, $fee_unpaid_score,
        $weight_all_att, $weight_all_marks, $weight_all_attempts, $weight_all_fee,
        $weight_am_att, $weight_am_marks,
        $weight_aa_att, $weight_aa_attempts,
        $weight_att_only, $weight_marks_only,
        $score_safe_max, $score_low_min, $score_low_max, $score_med_min, $score_med_max, $score_high_min,
        $user_id
    );
    
    if ($stmt->execute()) {
        sendResponse("success", null, "Risk rules updated successfully");
    } else {
        sendResponse("error", null, "Failed to update risk rules: " . $conn->error);
    }
    
} else {
    sendResponse("error", null, "Invalid request method");
}
?>
