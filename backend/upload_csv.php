<?php
/**
 * EduPredict - CSV Upload API (Faculty) - VERSION 2.0
 * Processes CSV files for student data, attendance, marks, etc.
 * 
 * CRITICAL: This file handles data integrity for ALL courses.
 * Follows Slot-J rules: NO DUPLICATES, IDEMPOTENT OPERATIONS
 * 
 * POST /upload_csv.php
 * Form-data: course_id, type (students|attendance|marks|attempts|fee), csv_data (string) OR file (multipart)
 * 
 * VERSION: 2.0 (2026-01-02) - Transaction-safe, No auto-risk calculation
 */
define('UPLOAD_VERSION', '2.0');

require_once 'db.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse("error", null, "Invalid request method");
}

$course_id = intval(getPostData('course_id'));
$type = getPostData('type'); // students, attendance, marks, attempts, fee

if (empty($course_id) || empty($type)) {
    sendResponse("error", null, "Course ID and type are required");
}

// Get CSV data - either from csv_data parameter or from file upload
$csvData = null;

// Method 1: CSV data sent as string parameter
$csv_data_param = getPostData('csv_data');
if (!empty($csv_data_param)) {
    $csvData = $csv_data_param;
}
// Method 2: Traditional file upload
else if (isset($_FILES['file']) && $_FILES['file']['error'] === UPLOAD_ERR_OK) {
    $csvData = file_get_contents($_FILES['file']['tmp_name']);
}

if (empty($csvData)) {
    sendResponse("error", null, "No CSV data provided. Please select a file.");
}

// Parse CSV data
$lines = explode("\n", $csvData);
$header = str_getcsv(array_shift($lines)); // Skip header

// === TRANSACTION START ===
$conn->begin_transaction();

$stats = [
    'inserted' => 0,
    'updated' => 0,
    'skipped' => 0,
    'errors' => []
];

try {
    foreach ($lines as $lineNum => $line) {
        $line = trim($line);
        if (empty($line)) continue;
        
        $row = str_getcsv($line);
        if (empty($row) || empty(trim($row[0]))) continue;
        
        try {
            switch ($type) {
                case 'students':
                    $result = processStudentRowSafe($conn, $course_id, $row);
                    if ($result === 'inserted') $stats['inserted']++;
                    else if ($result === 'updated') $stats['updated']++;
                    else $stats['skipped']++;
                    break;
                    
                case 'attendance':
                    $result = processAttendanceRowSafe($conn, $course_id, $row);
                    if ($result) $stats['updated']++;
                    else $stats['skipped']++;
                    break;
                    
                case 'marks':
                    $result = processMarksRowSafe($conn, $course_id, $row);
                    if ($result) $stats['updated']++;
                    else $stats['skipped']++;
                    break;
                    
                case 'attempts':
                    $result = processAttemptsRowSafe($conn, $course_id, $row);
                    if ($result) $stats['updated']++;
                    else $stats['skipped']++;
                    break;
                    
                case 'fee':
                    $result = processFeeRowSafe($conn, $course_id, $row);
                    if ($result) $stats['updated']++;
                    else $stats['skipped']++;
                    break;
                    
                default:
                    throw new Exception("Unknown type: $type");
            }
        } catch (Exception $e) {
            $stats['errors'][] = "Row " . ($lineNum + 2) . ": " . $e->getMessage();
            $stats['skipped']++;
        }
    }
    
    // === TRANSACTION COMMIT ===
    $conn->commit();
    
} catch (Exception $e) {
    // === TRANSACTION ROLLBACK ===
    $conn->rollback();
    sendResponse("error", null, "Upload failed: " . $e->getMessage());
}

// Build summary message
$totalProcessed = $stats['inserted'] + $stats['updated'];
$message = "$totalProcessed records processed";
if ($stats['inserted'] > 0) $message .= " ({$stats['inserted']} new)";
if ($stats['updated'] > 0) $message .= " ({$stats['updated']} updated)";
if ($stats['skipped'] > 0) $message .= " ({$stats['skipped']} skipped)";

sendResponse("success", [
    "version" => UPLOAD_VERSION, // For deployment verification
    "processed" => $totalProcessed,
    "inserted" => $stats['inserted'],
    "updated" => $stats['updated'],
    "skipped" => $stats['skipped'],
    "errors" => $stats['errors']
], $message);

// ========== SAFE HELPER FUNCTIONS ==========

/**
 * Process student row with STRICT duplicate prevention
 * Returns: 'inserted', 'updated', or 'skipped'
 */
function processStudentRowSafe($conn, $course_id, $row) {
    $reg_no = isset($row[0]) ? trim($row[0]) : '';
    $name = isset($row[1]) ? trim($row[1]) : '';
    $department = isset($row[2]) ? trim($row[2]) : '';
    $year = isset($row[3]) ? intval(trim($row[3])) : 0;
    $phone = isset($row[4]) ? trim($row[4]) : '';
    $email = isset($row[5]) ? trim($row[5]) : '';
    $parent_phone = isset($row[6]) ? trim($row[6]) : '';
    $parent_email = isset($row[7]) ? trim($row[7]) : '';
    
    if (empty($reg_no) || empty($name)) {
        throw new Exception("Missing reg_no or name");
    }
    
    $result = 'skipped';
    
    // Step 1: Check if student exists in STUDENTS table
    $stmt = $conn->prepare("SELECT student_id FROM students WHERE reg_no = ?");
    $stmt->bind_param("s", $reg_no);
    $stmt->execute();
    $res = $stmt->get_result();
    
    $student_id = 0;
    
    if ($res->num_rows > 0) {
        // Student exists - UPDATE details
        $existing = $res->fetch_assoc();
        $student_id = $existing['student_id'];
        
        $update = $conn->prepare("UPDATE students SET name=?, department=?, year=?, phone=?, email=?, parent_phone=?, parent_email=? WHERE student_id=?");
        $update->bind_param("ssissssi", $name, $department, $year, $phone, $email, $parent_phone, $parent_email, $student_id);
        $update->execute();
        $result = 'updated';
    } else {
        // Student does NOT exist - INSERT new
        $insert = $conn->prepare("INSERT INTO students (reg_no, name, department, year, phone, email, parent_phone, parent_email) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
        $insert->bind_param("ssisssss", $reg_no, $name, $department, $year, $phone, $email, $parent_phone, $parent_email);
        
        if ($insert->execute()) {
            $student_id = $conn->insert_id;
            $result = 'inserted';
        } else {
            // Race condition: Another process inserted. Try fetching again.
            $stmt->execute();
            $res = $stmt->get_result();
            if ($res->num_rows > 0) {
                $student_id = $res->fetch_assoc()['student_id'];
                $result = 'updated';
            } else {
                throw new Exception("Failed to create student: " . $conn->error);
            }
        }
    }
    
    // Step 2: Enroll student in course (ONLY if not already enrolled)
    $checkEnroll = $conn->prepare("SELECT id FROM course_students WHERE course_id = ? AND student_id = ?");
    $checkEnroll->bind_param("ii", $course_id, $student_id);
    $checkEnroll->execute();
    
    if ($checkEnroll->get_result()->num_rows == 0) {
        $enroll = $conn->prepare("INSERT INTO course_students (course_id, student_id) VALUES (?, ?)");
        $enroll->bind_param("ii", $course_id, $student_id);
        if (!$enroll->execute()) {
            // Ignore duplicate key errors (constraint exists)
            if ($conn->errno != 1062) {
                throw new Exception("Failed to enroll: " . $conn->error);
            }
        }
    }
    
    // Step 3: Initialize academic record (ONLY if not exists)
    $checkRec = $conn->prepare("SELECT record_id FROM academic_records WHERE student_id = ? AND course_id = ?");
    $checkRec->bind_param("ii", $student_id, $course_id);
    $checkRec->execute();
    
    if ($checkRec->get_result()->num_rows == 0) {
        $initRec = $conn->prepare("INSERT INTO academic_records (student_id, course_id, attendance, marks, attempts, fee_paid) VALUES (?, ?, 0, 0, 0, 1)");
        $initRec->bind_param("ii", $student_id, $course_id);
        if (!$initRec->execute()) {
            // Ignore duplicate key errors
            if ($conn->errno != 1062) {
                throw new Exception("Failed to create record: " . $conn->error);
            }
        }
    }
    
    return $result;
}

/**
 * Process attendance row - ONLY UPDATE existing students
 * Returns: true if updated, false if skipped
 */
function processAttendanceRowSafe($conn, $course_id, $row) {
    $reg_no = isset($row[0]) ? trim($row[0]) : '';
    $attendance = isset($row[1]) ? floatval(trim($row[1])) : 0;
    
    if (empty($reg_no)) return false;
    
    // Get student ID - MUST exist already
    $student_id = getStudentIdSafe($conn, $reg_no);
    if (!$student_id) {
        throw new Exception("Student not found: $reg_no (upload Students CSV first)");
    }
    
    // Check if academic record exists for this course
    $checkRec = $conn->prepare("SELECT record_id, attendance FROM academic_records WHERE student_id = ? AND course_id = ?");
    $checkRec->bind_param("ii", $student_id, $course_id);
    $checkRec->execute();
    $recResult = $checkRec->get_result();
    
    if ($recResult->num_rows == 0) {
        throw new Exception("No record for $reg_no in this course (upload Students CSV first)");
    }
    
    $prevRow = $recResult->fetch_assoc();
    $prevAttendance = floatval($prevRow['attendance']);
    $change = $attendance - $prevAttendance;
    
    // UPDATE existing record
    $stmt = $conn->prepare("UPDATE academic_records SET attendance = ?, attendance_prev = ?, attendance_change = ? WHERE student_id = ? AND course_id = ?");
    $stmt->bind_param("dddii", $attendance, $prevAttendance, $change, $student_id, $course_id);
    return $stmt->execute();
}

/**
 * Process marks row - ONLY UPDATE existing students
 */
function processMarksRowSafe($conn, $course_id, $row) {
    $reg_no = isset($row[0]) ? trim($row[0]) : '';
    
    if (empty($reg_no)) return false;
    
    // Calculate average from all mark columns
    $marks_values = [];
    for ($i = 1; $i < count($row); $i++) {
        $value = trim($row[$i]);
        if (is_numeric($value)) {
            $marks_values[] = floatval($value);
        }
    }
    
    if (empty($marks_values)) {
        throw new Exception("No valid marks found for $reg_no");
    }
    
    $average_marks = array_sum($marks_values) / count($marks_values);
    
    // Get student ID - MUST exist
    $student_id = getStudentIdSafe($conn, $reg_no);
    if (!$student_id) {
        throw new Exception("Student not found: $reg_no");
    }
    
    // Check record exists
    $checkRec = $conn->prepare("SELECT record_id, marks FROM academic_records WHERE student_id = ? AND course_id = ?");
    $checkRec->bind_param("ii", $student_id, $course_id);
    $checkRec->execute();
    $recResult = $checkRec->get_result();
    
    if ($recResult->num_rows == 0) {
        throw new Exception("No record for $reg_no in this course");
    }
    
    $prevRow = $recResult->fetch_assoc();
    $prevMarks = floatval($prevRow['marks']);
    $change = $average_marks - $prevMarks;
    
    // UPDATE
    $stmt = $conn->prepare("UPDATE academic_records SET marks = ?, marks_prev = ?, marks_change = ? WHERE student_id = ? AND course_id = ?");
    $stmt->bind_param("dddii", $average_marks, $prevMarks, $change, $student_id, $course_id);
    return $stmt->execute();
}

/**
 * Process attempts row
 */
function processAttemptsRowSafe($conn, $course_id, $row) {
    $reg_no = isset($row[0]) ? trim($row[0]) : '';
    $attempts = isset($row[1]) ? intval(trim($row[1])) : 0;
    
    if (empty($reg_no)) return false;
    
    $student_id = getStudentIdSafe($conn, $reg_no);
    if (!$student_id) {
        throw new Exception("Student not found: $reg_no");
    }
    
    $stmt = $conn->prepare("UPDATE academic_records SET attempts = ? WHERE student_id = ? AND course_id = ?");
    $stmt->bind_param("iii", $attempts, $student_id, $course_id);
    return $stmt->execute();
}

/**
 * Process fee row
 */
function processFeeRowSafe($conn, $course_id, $row) {
    $reg_no = isset($row[0]) ? trim($row[0]) : '';
    $fee_paid = isset($row[1]) ? trim($row[1]) : '0';
    
    if (empty($reg_no)) return false;
    
    $student_id = getStudentIdSafe($conn, $reg_no);
    if (!$student_id) {
        throw new Exception("Student not found: $reg_no");
    }
    
    $paid = filter_var($fee_paid, FILTER_VALIDATE_BOOLEAN) ? 1 : (intval($fee_paid) > 0 ? 1 : 0);
    
    $stmt = $conn->prepare("UPDATE academic_records SET fee_paid = ? WHERE student_id = ? AND course_id = ?");
    $stmt->bind_param("iii", $paid, $student_id, $course_id);
    return $stmt->execute();
}

/**
 * Get student ID by reg_no - returns null if not found (doesn't throw)
 */
function getStudentIdSafe($conn, $reg_no) {
    $stmt = $conn->prepare("SELECT student_id FROM students WHERE reg_no = ?");
    $stmt->bind_param("s", $reg_no);
    $stmt->execute();
    $result = $stmt->get_result();
    
    if ($result->num_rows === 0) {
        return null;
    }
    
    return $result->fetch_assoc()['student_id'];
}
?>
