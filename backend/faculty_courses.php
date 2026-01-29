<?php
/**
 * EduPredict - Course Management API (Faculty)
 * Create, list, and manage courses
 * 
 * GET /faculty_courses.php?user_id=X - List courses
 * POST /faculty_courses.php - Create course
 */

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // List courses for faculty
    $user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;
    
    if (empty($user_id)) {
        sendResponse("error", null, "User ID is required");
    }
    
    $stmt = $conn->prepare("
        SELECT c.*, 
               (SELECT COUNT(DISTINCT student_id) FROM course_students cs WHERE cs.course_id = c.course_id) as student_count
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
        // FIX: Only count LATEST risk status for each student
        $sql = "
            SELECT rs.risk_level, COUNT(DISTINCT rs.student_id) as count 
            FROM risk_status rs
            WHERE rs.course_id = $cid
            AND rs.risk_id = (
                SELECT MAX(rs2.risk_id) 
                FROM risk_status rs2 
                WHERE rs2.student_id = rs.student_id 
                AND rs2.course_id = rs.course_id
            )
            GROUP BY rs.risk_level
        ";
        $result = $conn->query($sql);
        $course['risk_summary'] = [];
        while ($row = $result->fetch_assoc()) {
            $course['risk_summary'][$row['risk_level']] = $row['count'];
        }
    }
    
    sendResponse("success", ["courses" => $courses]);
    
} elseif ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Create new course
    $faculty_id = getPostData('faculty_id');
    $course_code = getPostData('course_code');
    $course_name = getPostData('course_name');
    $slot = getPostData('slot');
    $start_date = getPostData('start_date');
    $end_date = getPostData('end_date');
    $student_type = getPostData('student_type');
    
    if (empty($faculty_id) || empty($course_code) || empty($course_name)) {
        sendResponse("error", null, "Faculty ID, Course Code and Course Name are required");
    }
    
    // Check if course code already exists
    $stmt = $conn->prepare("SELECT course_id FROM courses WHERE course_code = ?");
    $stmt->bind_param("s", $course_code);
    $stmt->execute();
    if ($stmt->get_result()->num_rows > 0) {
        sendResponse("error", null, "Course with this code already exists");
    }
    
    $stmt = $conn->prepare("INSERT INTO courses (course_code, course_name, slot, faculty_id, start_date, end_date, student_type) VALUES (?, ?, ?, ?, ?, ?, ?)");
    $stmt->bind_param("sssisss", $course_code, $course_name, $slot, $faculty_id, $start_date, $end_date, $student_type);
    
    if ($stmt->execute()) {
        sendResponse("success", ["course_id" => $conn->insert_id], "Course created successfully");
    } else {
        sendResponse("error", null, "Failed to create course: " . $conn->error);
    }
} elseif ($_SERVER['REQUEST_METHOD'] === 'PUT') {
    // Update existing course
    parse_str(file_get_contents("php://input"), $put_vars);
    
    $course_id = isset($put_vars['course_id']) ? intval($put_vars['course_id']) : 0;
    $course_code = isset($put_vars['course_code']) ? $put_vars['course_code'] : '';
    $course_name = isset($put_vars['course_name']) ? $put_vars['course_name'] : '';
    $slot = isset($put_vars['slot']) ? $put_vars['slot'] : '';
    $start_date = isset($put_vars['start_date']) ? $put_vars['start_date'] : '';
    $end_date = isset($put_vars['end_date']) ? $put_vars['end_date'] : '';
    $student_type = isset($put_vars['student_type']) ? $put_vars['student_type'] : '';
    
    if (empty($course_id)) {
        sendResponse("error", null, "Course ID is required");
    }
    
    // Check if new course code already exists for another course
    if (!empty($course_code)) {
        $stmt = $conn->prepare("SELECT course_id FROM courses WHERE course_code = ? AND course_id != ?");
        $stmt->bind_param("si", $course_code, $course_id);
        $stmt->execute();
        if ($stmt->get_result()->num_rows > 0) {
            sendResponse("error", null, "Course with this code already exists");
        }
    }
    
    // Build update query dynamically based on provided fields
    $updates = [];
    $params = [];
    $types = "";
    
    if (!empty($course_code)) {
        $updates[] = "course_code = ?";
        $params[] = $course_code;
        $types .= "s";
    }
    if (!empty($course_name)) {
        $updates[] = "course_name = ?";
        $params[] = $course_name;
        $types .= "s";
    }
    if (!empty($slot)) {
        $updates[] = "slot = ?";
        $params[] = $slot;
        $types .= "s";
    }
    if (!empty($start_date)) {
        $updates[] = "start_date = ?";
        $params[] = $start_date;
        $types .= "s";
    }
    if (!empty($end_date)) {
        $updates[] = "end_date = ?";
        $params[] = $end_date;
        $types .= "s";
    }
    if (!empty($student_type)) {
        $updates[] = "student_type = ?";
        $params[] = $student_type;
        $types .= "s";
    }
    
    if (empty($updates)) {
        sendResponse("error", null, "No fields to update");
    }
    
    $params[] = $course_id;
    $types .= "i";
    
    $sql = "UPDATE courses SET " . implode(", ", $updates) . " WHERE course_id = ?";
    $stmt = $conn->prepare($sql);
    $stmt->bind_param($types, ...$params);
    
    if ($stmt->execute()) {
        sendResponse("success", null, "Course updated successfully");
    } else {
        sendResponse("error", null, "Failed to update course: " . $conn->error);
    }

} elseif ($_SERVER['REQUEST_METHOD'] === 'DELETE') {
    // Delete course
    parse_str(file_get_contents("php://input"), $delete_vars);
    $course_id = isset($delete_vars['course_id']) ? intval($delete_vars['course_id']) : 0;
    
    // Also check GET parameter for course_id
    if (empty($course_id)) {
        $course_id = isset($_GET['course_id']) ? intval($_GET['course_id']) : 0;
    }
    
    if (empty($course_id)) {
        sendResponse("error", null, "Course ID is required");
    }
    
    // Start transaction
    $conn->begin_transaction();
    
    try {
        // Delete related records first (referential integrity)
        // Delete risk_status
        $conn->query("DELETE FROM risk_status WHERE course_id = $course_id");
        
        // Delete counselling_sessions for students in this course
        $conn->query("DELETE cs FROM counselling_sessions cs 
                      INNER JOIN course_students cst ON cs.student_id = cst.student_id 
                      WHERE cst.course_id = $course_id");
        
        // Delete academic_records
        $conn->query("DELETE FROM academic_records WHERE course_id = $course_id");
        
        // Delete course_students
        $conn->query("DELETE FROM course_students WHERE course_id = $course_id");
        
        // Delete the course itself
        $stmt = $conn->prepare("DELETE FROM courses WHERE course_id = ?");
        $stmt->bind_param("i", $course_id);
        $stmt->execute();
        
        if ($stmt->affected_rows > 0) {
            $conn->commit();
            sendResponse("success", null, "Course deleted successfully");
        } else {
            $conn->rollback();
            sendResponse("error", null, "Course not found");
        }
    } catch (Exception $e) {
        $conn->rollback();
        sendResponse("error", null, "Failed to delete course: " . $e->getMessage());
    }

} else {
    sendResponse("error", null, "Invalid request method");
}
?>
