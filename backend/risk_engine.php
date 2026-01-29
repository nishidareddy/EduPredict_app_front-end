<?php
/**
 * EduPredict - Risk Calculation Engine
 * Contains the rule-based risk classification logic
 * 
 * VERSION: 3.0 (2026-01-08) - Centralized Class with Dynamic Weightage
 */

class RiskEngine {
    private $conn;
    public $rules;

    public function __construct($conn) {
        $this->conn = $conn;
        $this->loadRules();
    }

    /**
     * Load Risk Rules Configuration from Database
     */
    public function loadRules() {
        $query = $this->conn->query("SELECT * FROM risk_rules_config WHERE config_id = 1");
        if ($query && $query->num_rows > 0) {
            $this->rules = $query->fetch_assoc();
        } else {
            // Fallback to hardcoded defaults
            $this->rules = [
                'att_safe_min' => 90.01, 'att_low_min' => 85.00, 'att_low_max' => 90.00,
                'att_med_min' => 80.00, 'att_med_max' => 84.99,
                'marks_safe_min' => 90.01, 'marks_low_min' => 80.00, 'marks_low_max' => 90.00,
                'marks_med_min' => 65.00, 'marks_med_max' => 79.99,
                'attempts_safe' => 0, 'attempts_low' => 1, 'attempts_med' => 2,
                'fee_paid_score' => 0.00, 'fee_unpaid_score' => 2.00,
                'weight_all_att' => 50, 'weight_all_marks' => 30, 'weight_all_attempts' => 10, 'weight_all_fee' => 10,
                'weight_am_att' => 60, 'weight_am_marks' => 40,
                'weight_aa_att' => 80, 'weight_aa_attempts' => 20,
                'weight_att_only' => 100, 'weight_marks_only' => 100,
                'score_safe_max' => 0.49, 'score_low_min' => 0.50, 'score_low_max' => 0.99,
                'score_med_min' => 1.00, 'score_med_max' => 1.49, 'score_high_min' => 1.50
            ];
        }
    }

    /**
     * Determine dynamic weights based on available data
     * Returns weights summing up to 100
     */
    public function calculateDynamicWeights($useAtt, $useMrk, $useAttp, $useFee) {
        $weights = ['attendance' => 0, 'marks' => 0, 'attempts' => 0, 'fee' => 0];

        // 1. All factors available
        if ($useAtt && $useMrk && $useAttp && $useFee) {
            return [
                'attendance' => $this->rules['weight_all_att'],
                'marks' => $this->rules['weight_all_marks'],
                'attempts' => $this->rules['weight_all_attempts'],
                'fee' => $this->rules['weight_all_fee']
            ];
        }

        // 2. Specific 2-factor combinations defined in DB
        if ($useAtt && $useMrk && !$useAttp && !$useFee) {
            return ['attendance' => $this->rules['weight_am_att'], 'marks' => $this->rules['weight_am_marks'], 'attempts' => 0, 'fee' => 0];
        }
        if ($useAtt && !$useMrk && $useAttp && !$useFee) {
            return ['attendance' => $this->rules['weight_aa_att'], 'marks' => 0, 'attempts' => $this->rules['weight_aa_attempts'], 'fee' => 0];
        }

        // 3. Fallback for any other combination - Dynamic Normalization
        $totalRaw = 0;
        if ($useAtt) $totalRaw += $this->rules['weight_all_att'];
        if ($useMrk) $totalRaw += $this->rules['weight_all_marks'];
        if ($useAttp) $totalRaw += $this->rules['weight_all_attempts'];
        if ($useFee) $totalRaw += $this->rules['weight_all_fee'];

        if ($totalRaw > 0) {
            if ($useAtt) $weights['attendance'] = round(($this->rules['weight_all_att'] / $totalRaw) * 100);
            if ($useMrk) $weights['marks'] = round(($this->rules['weight_all_marks'] / $totalRaw) * 100);
            if ($useAttp) $weights['attempts'] = round(($this->rules['weight_all_attempts'] / $totalRaw) * 100);
            if ($useFee) $weights['fee'] = round(($this->rules['weight_all_fee'] / $totalRaw) * 100);

            // Correct for rounding errors to ensure sum is exactly 100
            $sum = array_sum($weights);
            if ($sum != 100 && $sum > 0) {
                $maxKey = array_search(max($weights), $weights);
                $weights[$maxKey] += (100 - $sum);
            }
        } elseif ($useAtt) { // Ultimate fallback if weights are messed up
            $weights['attendance'] = 100;
        } elseif ($useMrk) {
            $weights['marks'] = 100;
        }

        return $weights;
    }

    /**
     * Calculate risk for a single student record
     */
    public function calculateRisk($attendance, $marks, $attempts, $fee_paid, $weights) {
        $factors = [];
        $finalScore = 0.0;

        // 1. Attendance Score (0-3)
        if ($weights['attendance'] > 0) {
            if ($attendance >= $this->rules['att_safe_min']) { $score = 0; $status = 'SAFE'; }
            else if ($attendance >= $this->rules['att_low_min']) { $score = 1; $status = 'LOW'; }
            else if ($attendance >= $this->rules['att_med_min']) { $score = 2; $status = 'MEDIUM'; }
            else { $score = 3; $status = 'HIGH'; }
            
            $factors['attendance'] = ['value' => $attendance, 'status' => $status, 'score' => $score];
            $finalScore += $score * ($weights['attendance'] / 100);
        }

        // 2. Marks Score (0-3)
        if ($weights['marks'] > 0) {
            if ($marks >= $this->rules['marks_safe_min']) { $score = 0; $status = 'SAFE'; }
            else if ($marks >= $this->rules['marks_low_min']) { $score = 1; $status = 'LOW'; }
            else if ($marks >= $this->rules['marks_med_min']) { $score = 2; $status = 'MEDIUM'; }
            else { $score = 3; $status = 'HIGH'; }
            
            $factors['marks'] = ['value' => $marks, 'status' => $status, 'score' => $score];
            $finalScore += $score * ($weights['marks'] / 100);
        }

        // 3. Attempts Score (0-3)
        if ($weights['attempts'] > 0) {
            if ($attempts <= $this->rules['attempts_safe']) { $score = 0; $status = 'SAFE'; }
            else if ($attempts <= $this->rules['attempts_low']) { $score = 1; $status = 'LOW'; }
            else if ($attempts <= $this->rules['attempts_med']) { $score = 2; $status = 'MEDIUM'; }
            else { $score = 3; $status = 'HIGH'; }
            
            $factors['attempts'] = ['value' => $attempts, 'status' => $status, 'score' => $score];
            $finalScore += $score * ($weights['attempts'] / 100);
        }

        // 4. Fee Score
        if ($weights['fee'] > 0) {
            if ($fee_paid == 1) {
                $score = $this->rules['fee_paid_score'];
                $status = 'SAFE';
            } else {
                $score = $this->rules['fee_unpaid_score'];
                $status = 'MEDIUM';
            }
            $factors['fee'] = ['value' => ($fee_paid ? 'Paid' : 'Unpaid'), 'status' => $status, 'score' => $score];
            $finalScore += $score * ($weights['fee'] / 100);
        }

        // Final Risk Level Determination
        if ($finalScore >= $this->rules['score_high_min']) $level = 'HIGH';
        else if ($finalScore >= $this->rules['score_med_min']) $level = 'MEDIUM';
        else if ($finalScore >= $this->rules['score_low_min']) $level = 'LOW';
        else $level = 'SAFE';

        return [
            'level' => $level,
            'score' => round($finalScore, 2),
            'factors' => $factors
        ];
    }
}

/**
 * Procedural Wrappers for Backward Compatibility
 */
function calculateRiskLevel($attendance, $marks, $attempts, $fee_paid = true) {
    global $conn;
    $engine = new RiskEngine($conn);
    $weights = $engine->calculateDynamicWeights(true, true, true, true);
    return $engine->calculateRisk($attendance, $marks, $attempts, $fee_paid ? 1 : 0, $weights);
}
?>
