-- =================================================================
-- FINAL FIX FOR DUPLICATES & DATA INTEGRITY (DEEP CLEAN)
-- Run this script in phpMyAdmin to permanently fix duplication
-- =================================================================

USE edupredict;

-- -----------------------------------------------------------------
-- 1. CLEAN DEPENDENT TABLES (Course Students, Records, Risk)
-- -----------------------------------------------------------------

-- Clean duplicates in COURSE_STUDENTS (Keep earliest enrollment)
DELETE t1 FROM course_students t1
INNER JOIN course_students t2 
WHERE t1.id > t2.id 
  AND t1.student_id = t2.student_id 
  AND t1.course_id = t2.course_id;

-- Clean duplicates in ACADEMIC_RECORDS (Keep latest update)
DELETE t1 FROM academic_records t1
INNER JOIN academic_records t2 
WHERE t1.record_id < t2.record_id 
  AND t1.student_id = t2.student_id 
  AND t1.course_id = t2.course_id;

-- Clean duplicates in RISK_STATUS (Keep latest analysis)
DELETE t1 FROM risk_status t1
INNER JOIN risk_status t2 
WHERE t1.risk_id < t2.risk_id 
  AND t1.student_id = t2.student_id 
  AND t1.course_id = t2.course_id
  AND t1.analysis_id = t2.analysis_id;

-- =================================================================
-- APPLY UNIQUE CONSTRAINTS (Robust & Idempotent)
-- =================================================================

-- 5. Course Students: Drop '_fix' key if exists, then add
SET @exist := (SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'course_students' AND index_name = 'unique_enrollment_fix' AND table_schema = DATABASE());
SET @sql := IF (@exist > 0, 'ALTER TABLE course_students DROP INDEX unique_enrollment_fix', 'SELECT "Index unique_enrollment_fix not found"');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE course_students ADD UNIQUE KEY unique_enrollment_fix (course_id, student_id);

-- 6. Academic Records: Drop '_fix' key if exists, then add
SET @exist := (SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'academic_records' AND index_name = 'unique_record_fix' AND table_schema = DATABASE());
SET @sql := IF (@exist > 0, 'ALTER TABLE academic_records DROP INDEX unique_record_fix', 'SELECT "Index unique_record_fix not found"');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE academic_records ADD UNIQUE KEY unique_record_fix (student_id, course_id);

-- 7. Risk Status: Drop '_fix' key if exists, then add
SET @exist := (SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'risk_status' AND index_name = 'unique_risk_fix' AND table_schema = DATABASE());
SET @sql := IF (@exist > 0, 'ALTER TABLE risk_status DROP INDEX unique_risk_fix', 'SELECT "Index unique_risk_fix not found"');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE risk_status ADD UNIQUE KEY unique_risk_fix (student_id, course_id, analysis_id);

-- -----------------------------------------------------------------
-- 3. CLEANUP STUDENTS TABLE (The tricky part)
-- -----------------------------------------------------------------

-- This query identifies duplicates to delete (Keep the one with MIN id)
DELETE s1 FROM students s1
INNER JOIN students s2 
WHERE s1.student_id > s2.student_id 
  AND s1.reg_no = s2.reg_no;

-- 8. Students: Drop '_fix' key if exists, then add
SET @exist := (SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'students' AND index_name = 'unique_reg_no_fix' AND table_schema = DATABASE());
SET @sql := IF (@exist > 0, 'ALTER TABLE students DROP INDEX unique_reg_no_fix', 'SELECT "Index unique_reg_no_fix not found"');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE students ADD UNIQUE KEY unique_reg_no_fix (reg_no);

SELECT 'Deep Cleanup Completed' as Status;
