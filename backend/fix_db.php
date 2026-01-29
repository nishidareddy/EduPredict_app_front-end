<?php
/**
 * EduPredict - CRITICAL Database Integrity Fixer
 * 
 * RUN THIS SCRIPT ONCE to fix all duplication issues.
 * Safe to run multiple times (idempotent).
 * 
 * What this script does:
 * 1. Cleans ALL duplicate entries from critical tables
 * 2. Applies UNIQUE constraints to prevent future duplicates
 * 3. Creates missing tables for new features
 * 4. Migrates legacy data
 */

require_once 'db.php';

header('Content-Type: text/plain; charset=utf-8');

echo "================================================\n";
echo "   EDUPREDICT DATABASE INTEGRITY FIXER v2.0\n";
echo "================================================\n\n";

function run_query($conn, $description, $sql, $ignore_errors = []) {
    echo "▶ $description\n";
    echo "  SQL: " . substr(preg_replace('/\s+/', ' ', $sql), 0, 80) . "...\n";
    
    try {
        if ($conn->query($sql) === TRUE) {
            $affected = $conn->affected_rows;
            echo "  ✅ Success" . ($affected > 0 ? " ($affected rows affected)" : "") . "\n";
            return true;
        } else {
            if (in_array($conn->errno, $ignore_errors)) {
                echo "  ⚠️ Skipped (already done): " . $conn->error . "\n";
                return true;
            } else {
                echo "  ❌ Error [{$conn->errno}]: " . $conn->error . "\n";
                return false;
            }
        }
    } catch (Exception $e) {
        echo "  ❌ Exception: " . $e->getMessage() . "\n";
        return false;
    }
}

// ============================================================
// STEP 1: AGGRESSIVE DUPLICATE CLEANUP
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 1: CLEANING ALL DUPLICATE DATA\n";
echo str_repeat("=", 50) . "\n\n";

// 1a. Clean duplicate enrollments (keep oldest)
run_query($conn, "Remove duplicate course_students entries",
    "DELETE t1 FROM course_students t1
     INNER JOIN course_students t2 
     WHERE t1.id > t2.id 
       AND t1.student_id = t2.student_id 
       AND t1.course_id = t2.course_id"
);

// 1b. Clean duplicate academic records (keep newest)
run_query($conn, "Remove duplicate academic_records entries",
    "DELETE t1 FROM academic_records t1
     INNER JOIN academic_records t2 
     WHERE t1.record_id < t2.record_id 
       AND t1.student_id = t2.student_id 
       AND t1.course_id = t2.course_id"
);

// 1c. Clean duplicate risk_status entries (keep newest per analysis)
run_query($conn, "Remove duplicate risk_status entries (same analysis)",
    "DELETE t1 FROM risk_status t1
     INNER JOIN risk_status t2 
     WHERE t1.risk_id < t2.risk_id 
       AND t1.student_id = t2.student_id 
       AND t1.course_id = t2.course_id
       AND COALESCE(t1.analysis_id, 0) = COALESCE(t2.analysis_id, 0)"
);

// 1d. Clean duplicate students by reg_no (keep oldest)
run_query($conn, "Remove duplicate students by reg_no",
    "DELETE s1 FROM students s1
     INNER JOIN students s2 
     WHERE s1.student_id > s2.student_id 
       AND s1.reg_no = s2.reg_no"
);

// ============================================================
// STEP 2: APPLY UNIQUE CONSTRAINTS
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 2: APPLYING UNIQUE CONSTRAINTS\n";
echo str_repeat("=", 50) . "\n\n";

// Error codes to ignore: 1061 = Duplicate key name, 1062 = Duplicate entry
$ignore = [1061];

// 2a. course_students: One enrollment per student per course
run_query($conn, "Add UNIQUE constraint on course_students (course_id, student_id)",
    "ALTER TABLE course_students ADD UNIQUE KEY unique_enrollment (course_id, student_id)",
    $ignore
);

// 2b. academic_records: One record per student per course
run_query($conn, "Add UNIQUE constraint on academic_records (student_id, course_id)",
    "ALTER TABLE academic_records ADD UNIQUE KEY unique_academic (student_id, course_id)",
    $ignore
);

// 2c. risk_status: One status per student per course per analysis
// First check if analysis_id column exists
$check = $conn->query("SHOW COLUMNS FROM risk_status LIKE 'analysis_id'");
if ($check->num_rows == 0) {
    run_query($conn, "Add analysis_id column to risk_status",
        "ALTER TABLE risk_status ADD COLUMN analysis_id INT DEFAULT 0 AFTER course_id"
    );
}

run_query($conn, "Add UNIQUE constraint on risk_status (student_id, course_id, analysis_id)",
    "ALTER TABLE risk_status ADD UNIQUE KEY unique_risk_analysis (student_id, course_id, analysis_id)",
    $ignore
);

// 2d. students: Unique reg_no globally
run_query($conn, "Add UNIQUE constraint on students (reg_no)",
    "ALTER TABLE students ADD UNIQUE KEY unique_reg_no (reg_no)",
    $ignore
);

// ============================================================
// STEP 3: ENSURE REQUIRED COLUMNS EXIST
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 3: ADDING MISSING COLUMNS\n";
echo str_repeat("=", 50) . "\n\n";

// risk_status columns
$columns_to_add = [
    ['risk_status', 'counselling_status', "ENUM('not_sent','sent','accepted','completed','rejected','failed') DEFAULT 'not_sent'"],
    ['risk_status', 'risk_score', "DECIMAL(5,2) DEFAULT 0"],
    ['risk_status', 'snapshot_attendance', "DECIMAL(5,2) DEFAULT 0"],
    ['risk_status', 'snapshot_marks', "DECIMAL(5,2) DEFAULT 0"],
    ['academic_records', 'attendance_prev', "DECIMAL(5,2) DEFAULT 0"],
    ['academic_records', 'attendance_change', "DECIMAL(5,2) DEFAULT 0"],
    ['academic_records', 'marks_prev', "DECIMAL(5,2) DEFAULT 0"],
    ['academic_records', 'marks_change', "DECIMAL(5,2) DEFAULT 0"]
];

foreach ($columns_to_add as $col) {
    $table = $col[0];
    $column = $col[1];
    $definition = $col[2];
    
    $check = $conn->query("SHOW COLUMNS FROM $table LIKE '$column'");
    if ($check->num_rows == 0) {
        run_query($conn, "Add column $table.$column",
            "ALTER TABLE $table ADD COLUMN $column $definition"
        );
    } else {
        echo "▶ Column $table.$column already exists - skipping\n";
    }
}

// ============================================================
// STEP 4: CREATE MISSING TABLES
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 4: CREATING MISSING TABLES\n";
echo str_repeat("=", 50) . "\n\n";

// 4a. analysis_history
run_query($conn, "Create analysis_history table",
    "CREATE TABLE IF NOT EXISTS analysis_history (
        analysis_id INT AUTO_INCREMENT PRIMARY KEY,
        course_id INT NOT NULL,
        total_students INT DEFAULT 0,
        avg_attendance DECIMAL(5,2) DEFAULT 0,
        avg_marks DECIMAL(5,2) DEFAULT 0,
        risk_counts JSON DEFAULT NULL,
        created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE
    )"
);

// 4b. student_groups
run_query($conn, "Create student_groups table",
    "CREATE TABLE IF NOT EXISTS student_groups (
        group_id INT AUTO_INCREMENT PRIMARY KEY,
        course_id INT NOT NULL,
        group_name VARCHAR(50) NOT NULL,
        group_mode VARCHAR(20) DEFAULT 'balanced',
        avg_risk_score DECIMAL(5,2) DEFAULT 0,
        created_by INT,
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE
    )"
);

// 4c. student_group_members
run_query($conn, "Create student_group_members table",
    "CREATE TABLE IF NOT EXISTS student_group_members (
        id INT AUTO_INCREMENT PRIMARY KEY,
        group_id INT NOT NULL,
        student_id INT NOT NULL,
        joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (group_id) REFERENCES student_groups(group_id) ON DELETE CASCADE,
        FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
        UNIQUE KEY unique_group_member (group_id, student_id)
    )"
);

// 4d. mentor_mentees
run_query($conn, "Create mentor_mentees table",
    "CREATE TABLE IF NOT EXISTS mentor_mentees (
        id INT AUTO_INCREMENT PRIMARY KEY,
        mentor_id INT NOT NULL,
        student_id INT NOT NULL,
        assigned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        FOREIGN KEY (mentor_id) REFERENCES users(user_id) ON DELETE CASCADE,
        FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
        UNIQUE KEY unique_mentorship (mentor_id, student_id)
    )"
);

// ============================================================
// STEP 5: MIGRATE LEGACY DATA
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 5: MIGRATING LEGACY DATA\n";
echo str_repeat("=", 50) . "\n\n";

// Sync mentor assignments
run_query($conn, "Sync mentor_mentees from students table",
    "INSERT IGNORE INTO mentor_mentees (mentor_id, student_id)
     SELECT mentor_id, student_id FROM students 
     WHERE mentor_id IS NOT NULL AND mentor_id > 0"
);

// ============================================================
// STEP 6: VERIFY DATA INTEGRITY
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
echo "STEP 6: VERIFYING DATA INTEGRITY\n";
echo str_repeat("=", 50) . "\n\n";

// Check for remaining duplicates
$tables_to_check = [
    ['course_students', 'course_id, student_id'],
    ['academic_records', 'student_id, course_id'],
    ['students', 'reg_no']
];

$all_clean = true;
foreach ($tables_to_check as $check) {
    $table = $check[0];
    $columns = $check[1];
    
    $result = $conn->query("SELECT $columns, COUNT(*) as cnt FROM $table GROUP BY $columns HAVING cnt > 1");
    $dupes = $result->num_rows;
    
    if ($dupes > 0) {
        echo "⚠️ WARNING: $table still has $dupes duplicate groups\n";
        $all_clean = false;
    } else {
        echo "✅ $table: No duplicates\n";
    }
}

// Count records
echo "\n--- Record Counts ---\n";
$counts = [
    'students' => $conn->query("SELECT COUNT(*) as cnt FROM students")->fetch_assoc()['cnt'],
    'course_students' => $conn->query("SELECT COUNT(*) as cnt FROM course_students")->fetch_assoc()['cnt'],
    'academic_records' => $conn->query("SELECT COUNT(*) as cnt FROM academic_records")->fetch_assoc()['cnt'],
    'risk_status' => $conn->query("SELECT COUNT(*) as cnt FROM risk_status")->fetch_assoc()['cnt']
];

foreach ($counts as $table => $count) {
    echo "$table: $count records\n";
}

// ============================================================
// DONE
// ============================================================
echo "\n" . str_repeat("=", 50) . "\n";
if ($all_clean) {
    echo "✅ DATABASE INTEGRITY FIX COMPLETED SUCCESSFULLY\n";
} else {
    echo "⚠️ FIX COMPLETED WITH WARNINGS - RUN AGAIN IF NEEDED\n";
}
echo str_repeat("=", 50) . "\n";
?>
