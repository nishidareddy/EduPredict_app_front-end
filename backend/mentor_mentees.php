<?php
/**
 * EduPredict - Mentor Mentees API
 * Manage mentees (list, add, edit)
 * 
 * GET /mentor_mentees.php?user_id=X - List mentees
 * POST /mentor_mentees.php - Add/Update mentee
 */

require_once 'db.php';

$method = $_SERVER['REQUEST_METHOD'];

// Parse POST data once
$postData = [];
if ($method === 'POST') {
    // Try to get from $_POST first
    if (!empty($_POST)) {
        $postData = $_POST;
    } else {
        // Try JSON input
        $json = file_get_contents('php://input');
        $decoded = json_decode($json, true);
        if ($decoded) {
            $postData = $decoded;
        }
    }
}

function getParam($key, $default = '') {
    global $postData;
    return isset($postData[$key]) ? trim($postData[$key]) : $default;
}

if ($method === 'GET') {
    // List mentor's mentees
    $user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;
    $search = isset($_GET['search']) ? $_GET['search'] : '';
    
    if (empty($user_id)) {
        sendResponse("error", null, "User ID is required");
    }
    
    $query = "
        SELECT 
            s.*,
            (SELECT risk_level FROM risk_status rs WHERE rs.student_id = s.student_id ORDER BY updated_at DESC LIMIT 1) as risk_level,
            (SELECT risk_reason FROM risk_status rs WHERE rs.student_id = s.student_id ORDER BY updated_at DESC LIMIT 1) as risk_reason,
            (SELECT COUNT(*) FROM counselling_sessions cs WHERE cs.student_id = s.student_id) as counselling_count
        FROM students s
        WHERE s.mentor_id = ?
    ";
    
    if (!empty($search)) {
        $query .= " AND (s.name LIKE ? OR s.reg_no LIKE ?)";
    }
    
    $query .= " ORDER BY s.name";
    
    $stmt = $conn->prepare($query);
    
    if ($stmt === false) {
        sendResponse("error", null, "Query prepare failed: " . $conn->error);
    }
    
    if (!empty($search)) {
        $search_param = "%$search%";
        $stmt->bind_param("iss", $user_id, $search_param, $search_param);
    } else {
        $stmt->bind_param("i", $user_id);
    }
    
    $stmt->execute();
    $mentees = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
    
    sendResponse("success", ["mentees" => $mentees, "count" => count($mentees)]);
    
} elseif ($method === 'POST') {
    // Add new mentee or update existing
    $mentor_id = intval(getParam('mentor_id', 0));
    $student_id = intval(getParam('student_id', 0));
    $reg_no = getParam('reg_no', '');
    $name = getParam('name', '');
    $department = getParam('department', '');
    $year = intval(getParam('year', 0));
    $phone = getParam('phone', '');
    $email = getParam('email', '');
    $parent_phone = getParam('parent_phone', '');
    $parent_email = getParam('parent_email', '');
    
    // Debug: Log received data
    error_log("Mentor Mentees POST - mentor_id: $mentor_id, student_id: $student_id, reg_no: $reg_no, name: $name");
    
    if (empty($mentor_id) || empty($reg_no) || empty($name)) {
        sendResponse("error", null, "Mentor ID ($mentor_id), Registration No ($reg_no), and Name ($name) are required");
    }
    
    // If student_id is provided (> 0), this is an update operation
    if ($student_id > 0) {
        $stmt = $conn->prepare("UPDATE students SET name = ?, department = ?, year = ?, phone = ?, email = ?, parent_phone = ?, parent_email = ? WHERE student_id = ?");
        if ($stmt === false) {
            sendResponse("error", null, "Prepare failed: " . $conn->error);
        }
        $stmt->bind_param("ssissssi", $name, $department, $year, $phone, $email, $parent_phone, $parent_email, $student_id);
        
        if ($stmt->execute()) {
            sendResponse("success", null, "Mentee updated successfully");
        } else {
            sendResponse("error", null, "Failed to update mentee: " . $stmt->error);
        }
    } else {
        // Check if student exists by reg_no
        $stmt = $conn->prepare("SELECT student_id, mentor_id FROM students WHERE reg_no = ?");
        if ($stmt === false) {
            sendResponse("error", null, "Prepare failed: " . $conn->error);
        }
        $stmt->bind_param("s", $reg_no);
        $stmt->execute();
        $result = $stmt->get_result();
        
        if ($result->num_rows > 0) {
            $existing = $result->fetch_assoc();
            $existing_id = intval($existing['student_id']);
            $existing_mentor = $existing['mentor_id'];
            
            // If student already has a mentor assigned
            if ($existing_mentor !== null && intval($existing_mentor) > 0) {
                if (intval($existing_mentor) === $mentor_id) {
                    sendResponse("error", null, "Student is already your mentee.");
                } else {
                    sendResponse("error", null, "Student is already another mentor's mentee.");
                }
                exit;
            }
            
            // If student exists but has no mentor, assign to this mentor
            $stmt = $conn->prepare("UPDATE students SET mentor_id = ?, name = ?, department = ?, year = ?, phone = ?, email = ?, parent_phone = ?, parent_email = ? WHERE student_id = ?");
            if ($stmt === false) {
                sendResponse("error", null, "Prepare failed: " . $conn->error);
            }
            $stmt->bind_param("ississssi", $mentor_id, $name, $department, $year, $phone, $email, $parent_phone, $parent_email, $existing_id);
            
            if ($stmt->execute()) {
                sendResponse("success", ["student_id" => $existing_id], "Mentee assigned to you successfully");
            } else {
                sendResponse("error", null, "Failed to update mentee: " . $stmt->error);
            }
        } else {
            // Insert new student
            $stmt = $conn->prepare("INSERT INTO students (reg_no, name, department, year, phone, email, parent_phone, parent_email, mentor_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)");
            if ($stmt === false) {
                sendResponse("error", null, "Prepare failed: " . $conn->error);
            }
            $stmt->bind_param("sssissssi", $reg_no, $name, $department, $year, $phone, $email, $parent_phone, $parent_email, $mentor_id);
            
            if ($stmt->execute()) {
                $new_id = $conn->insert_id;
                sendResponse("success", ["student_id" => $new_id], "Mentee added successfully");
            } else {
                sendResponse("error", null, "Failed to add mentee: " . $stmt->error);
            }
        }
    }
    
} elseif ($method === 'DELETE') {
    // Remove mentee from mentor (DOES NOT DELETE STUDENT)
    // This only removes the mentor-student relationship
    if (empty($postData)) {
        $json = file_get_contents('php://input');
        $decoded = json_decode($json, true);
        if ($decoded) {
            $postData = $decoded;
        }
    }
    
    $student_id = intval(getParam('student_id', 0));
    $mentor_id = intval(getParam('mentor_id', 0));
    
    if (empty($student_id) && isset($_GET['student_id'])) {
        $student_id = intval($_GET['student_id']);
    }
    if (empty($mentor_id) && isset($_GET['mentor_id'])) {
        $mentor_id = intval($_GET['mentor_id']);
    }
    
    if (empty($student_id)) {
        sendResponse("error", null, "Student ID is required");
    }
    
    // METHOD 1: If mentor_mentees table exists, remove from there
    $tableCheck = $conn->query("SHOW TABLES LIKE 'mentor_mentees'");
    if ($tableCheck && $tableCheck->num_rows > 0) {
        // Remove from mentor_mentees table only
        $stmt = $conn->prepare("DELETE FROM mentor_mentees WHERE student_id = ? AND mentor_id = ?");
        $stmt->bind_param("ii", $student_id, $mentor_id);
        $stmt->execute();
    }
    
    // METHOD 2: Also clear mentor_id in students table (for compatibility)
    // This ONLY removes the mentor relationship, NOT the student
    $stmt = $conn->prepare("UPDATE students SET mentor_id = NULL WHERE student_id = ?");
    $stmt->bind_param("i", $student_id);
    
    if ($stmt->execute()) {
        sendResponse("success", null, "Mentee removed from your list (student data preserved for faculty)");
    } else {
        sendResponse("error", null, "Failed to remove mentee: " . $stmt->error);
    }
    
} else {
    sendResponse("error", null, "Invalid request method");
}
?>
