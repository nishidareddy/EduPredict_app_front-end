-- ============================================================
-- EDUPREDICT DATABASE VERIFICATION QUERIES
-- Run these queries in your MySQL/phpMyAdmin to verify schema
-- ============================================================

-- ============================================================
-- SECTION 1: CHECK FOR EXISTING DUPLICATES
-- ============================================================

-- 1a. Check for duplicate enrollments in course_students
SELECT 'DUPLICATE ENROLLMENTS' as check_type;
SELECT course_id, student_id, COUNT(*) as duplicate_count 
FROM course_students 
GROUP BY course_id, student_id 
HAVING COUNT(*) > 1;

-- 1b. Check for duplicate academic records
SELECT 'DUPLICATE ACADEMIC RECORDS' as check_type;
SELECT student_id, course_id, COUNT(*) as duplicate_count 
FROM academic_records 
GROUP BY student_id, course_id 
HAVING COUNT(*) > 1;

-- 1c. Check for duplicate students by reg_no
SELECT 'DUPLICATE STUDENTS' as check_type;
SELECT reg_no, COUNT(*) as duplicate_count 
FROM students 
GROUP BY reg_no 
HAVING COUNT(*) > 1;

-- 1d. Check for duplicate risk_status per analysis
SELECT 'DUPLICATE RISK STATUS' as check_type;
SELECT student_id, course_id, COALESCE(analysis_id, 0) as analysis_id, COUNT(*) as duplicate_count 
FROM risk_status 
GROUP BY student_id, course_id, COALESCE(analysis_id, 0) 
HAVING COUNT(*) > 1;

-- ============================================================
-- SECTION 2: CHECK UNIQUE CONSTRAINTS EXIST
-- ============================================================

SELECT 'CHECKING UNIQUE CONSTRAINTS' as check_type;

-- 2a. Check course_students constraints
SELECT 'course_students constraints:' as info;
SHOW INDEX FROM course_students WHERE Non_unique = 0;

-- 2b. Check academic_records constraints
SELECT 'academic_records constraints:' as info;
SHOW INDEX FROM academic_records WHERE Non_unique = 0;

-- 2c. Check students constraints
SELECT 'students constraints:' as info;
SHOW INDEX FROM students WHERE Non_unique = 0;

-- 2d. Check risk_status constraints
SELECT 'risk_status constraints:' as info;
SHOW INDEX FROM risk_status WHERE Non_unique = 0;

-- ============================================================
-- SECTION 3: CHECK REQUIRED COLUMNS EXIST
-- ============================================================

SELECT 'CHECKING REQUIRED COLUMNS' as check_type;

-- 3a. Check risk_status columns
SELECT 'risk_status columns:' as info;
SHOW COLUMNS FROM risk_status;

-- 3b. Check academic_records columns
SELECT 'academic_records columns:' as info;
SHOW COLUMNS FROM academic_records;

-- ============================================================
-- SECTION 4: CHECK REQUIRED TABLES EXIST
-- ============================================================

SELECT 'CHECKING REQUIRED TABLES' as check_type;

-- List all tables
SHOW TABLES;

-- Check specific tables
SELECT 
    (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'analysis_history') as analysis_history_exists,
    (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'student_groups') as student_groups_exists,
    (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'student_group_members') as group_members_exists,
    (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'mentor_mentees') as mentor_mentees_exists;

-- ============================================================
-- SECTION 5: DATA SUMMARY (Per Course)
-- ============================================================

SELECT 'DATA SUMMARY PER COURSE' as check_type;

SELECT 
    c.course_id,
    c.course_name,
    (SELECT COUNT(DISTINCT cs.student_id) FROM course_students cs WHERE cs.course_id = c.course_id) as enrolled_students,
    (SELECT COUNT(*) FROM academic_records ar WHERE ar.course_id = c.course_id) as academic_records,
    (SELECT COUNT(*) FROM risk_status rs WHERE rs.course_id = c.course_id) as risk_entries,
    (SELECT COUNT(DISTINCT rs.analysis_id) FROM risk_status rs WHERE rs.course_id = c.course_id) as analysis_runs
FROM courses c;

-- ============================================================
-- SECTION 6: INTEGRITY CHECK (CRITICAL)
-- ============================================================

SELECT 'INTEGRITY CHECK' as check_type;

-- For each course, enrolled students should match unique academic records
SELECT 
    c.course_id,
    c.course_name,
    COUNT(DISTINCT cs.student_id) as enrolled,
    COUNT(DISTINCT ar.student_id) as has_records,
    CASE 
        WHEN COUNT(DISTINCT cs.student_id) = COUNT(DISTINCT ar.student_id) THEN 'OK'
        ELSE 'MISMATCH'
    END as status
FROM courses c
LEFT JOIN course_students cs ON cs.course_id = c.course_id
LEFT JOIN academic_records ar ON ar.course_id = c.course_id AND ar.student_id = cs.student_id
GROUP BY c.course_id, c.course_name;

-- ============================================================
-- SECTION 7: FIX COMMANDS (Run if issues found)
-- ============================================================

-- ONLY RUN THESE IF SECTION 1 SHOWS DUPLICATES:

-- Fix 1: Remove duplicate course_students (keep oldest)
/*
DELETE t1 FROM course_students t1
INNER JOIN course_students t2 
WHERE t1.id > t2.id 
  AND t1.student_id = t2.student_id 
  AND t1.course_id = t2.course_id;
*/

-- Fix 2: Remove duplicate academic_records (keep newest)
/*
DELETE t1 FROM academic_records t1
INNER JOIN academic_records t2 
WHERE t1.record_id < t2.record_id 
  AND t1.student_id = t2.student_id 
  AND t1.course_id = t2.course_id;
*/

-- Fix 3: Remove duplicate students (keep oldest)
/*
DELETE s1 FROM students s1
INNER JOIN students s2 
WHERE s1.student_id > s2.student_id 
  AND s1.reg_no = s2.reg_no;
*/

-- Fix 4: Add missing unique constraints
/*
ALTER TABLE course_students ADD UNIQUE KEY unique_enrollment (course_id, student_id);
ALTER TABLE academic_records ADD UNIQUE KEY unique_academic (student_id, course_id);
ALTER TABLE students ADD UNIQUE KEY unique_reg_no (reg_no);
ALTER TABLE risk_status ADD UNIQUE KEY unique_risk_analysis (student_id, course_id, analysis_id);
*/

-- ============================================================
-- END OF VERIFICATION QUERIES
-- ============================================================
