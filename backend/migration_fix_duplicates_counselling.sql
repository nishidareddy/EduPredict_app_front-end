-- ================================================
-- SAFE DATABASE FIX - Run queries ONE BY ONE
-- Skip any that give "Duplicate column" errors - that's OK!
-- ================================================

USE edupredict;

-- ================================================
-- STEP 1: CLEANUP DUPLICATES (Run these first)
-- ================================================

-- 1a. Clean duplicate academic_records
DELETE ar1 FROM academic_records ar1
INNER JOIN academic_records ar2
WHERE ar1.record_id < ar2.record_id
  AND ar1.student_id = ar2.student_id
  AND ar1.course_id = ar2.course_id;

-- 1b. Clean duplicate risk_status
DELETE rs1 FROM risk_status rs1
INNER JOIN risk_status rs2
WHERE rs1.risk_id < rs2.risk_id
  AND rs1.student_id = rs2.student_id
  AND rs1.course_id = rs2.course_id;

-- ================================================
-- STEP 2: ADD NEW COLUMNS (Skip errors if already exist)
-- RUN EACH ALTER SEPARATELY!
-- ================================================

-- Run these one at a time in phpMyAdmin:
ALTER TABLE academic_records ADD COLUMN attendance_prev FLOAT DEFAULT NULL;
ALTER TABLE academic_records ADD COLUMN marks_prev FLOAT DEFAULT NULL;
ALTER TABLE academic_records ADD COLUMN attendance_change FLOAT DEFAULT 0;
ALTER TABLE academic_records ADD COLUMN marks_change FLOAT DEFAULT 0;

ALTER TABLE risk_status ADD COLUMN risk_score FLOAT DEFAULT 0;
ALTER TABLE risk_status ADD COLUMN risk_factors TEXT DEFAULT NULL;
ALTER TABLE risk_status ADD COLUMN counselling_status ENUM('NOT_SENT','SENT','ACCEPTED','REJECTED','COMPLETED') DEFAULT 'NOT_SENT';
ALTER TABLE risk_status ADD COLUMN sent_at DATETIME DEFAULT NULL;
ALTER TABLE risk_status ADD COLUMN accepted_at DATETIME DEFAULT NULL;
ALTER TABLE risk_status ADD COLUMN completed_at DATETIME DEFAULT NULL;

-- ================================================
-- STEP 3: VERIFY - Should return 0 rows
-- ================================================
SELECT student_id, course_id, COUNT(*) as cnt 
FROM academic_records 
GROUP BY student_id, course_id 
HAVING cnt > 1;

SELECT student_id, course_id, COUNT(*) as cnt 
FROM risk_status 
GROUP BY student_id, course_id 
HAVING cnt > 1;
