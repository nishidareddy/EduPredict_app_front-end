-- ================================================
-- EduPredict: Trends & Analysis History Schema (FIXED)
-- ================================================

-- 1. Create Analysis History Table
CREATE TABLE IF NOT EXISTS analysis_history (
    analysis_id INT AUTO_INCREMENT PRIMARY KEY,
    course_id INT NOT NULL,
    total_students INT DEFAULT 0,
    avg_attendance FLOAT DEFAULT 0,
    avg_marks FLOAT DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE
);

-- 2. Modify Risk Status Table for History
-- FIX: Create replacement indexes FIRST so Foreign Keys don't break
-- The UNIQUE KEY 'unique_risk' (student_id, course_id) was likely supporting the FK on student_id.

-- Add standard index for student_id (to support FK)
CREATE INDEX IF NOT EXISTS idx_student_risk ON risk_status(student_id);

-- Add standard index for course_id (to support FK)
CREATE INDEX IF NOT EXISTS idx_course_risk ON risk_status(course_id);

-- Now safe to drop the UNIQUE constraint
DROP PROCEDURE IF EXISTS DropUniqueRiskIndex;
DELIMITER $$
CREATE PROCEDURE DropUniqueRiskIndex()
BEGIN
    IF EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS 
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'risk_status' AND INDEX_NAME = 'unique_risk'
    ) THEN
        ALTER TABLE risk_status DROP INDEX unique_risk;
    END IF;
END$$
DELIMITER ;
CALL DropUniqueRiskIndex();
DROP PROCEDURE IF EXISTS DropUniqueRiskIndex;

-- Add new columns for history tracking
-- Using simple ALTER statements (will fail safely if column exists in some versions, or just duplicate work)
SET @dbname = DATABASE();
SET @tablename = "risk_status";
SET @columnname = "analysis_id";
SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE
      (table_name = @tablename)
      AND (table_schema = @dbname)
      AND (column_name = @columnname)
  ) > 0,
  "SELECT 1",
  "ALTER TABLE risk_status ADD COLUMN analysis_id INT DEFAULT NULL"
));
PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;

SET @columnname = "snapshot_attendance";
SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE
      (table_name = @tablename)
      AND (table_schema = @dbname)
      AND (column_name = @columnname)
  ) > 0,
  "SELECT 1",
  "ALTER TABLE risk_status ADD COLUMN snapshot_attendance FLOAT DEFAULT NULL"
));
PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;

SET @columnname = "snapshot_marks";
SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE
      (table_name = @tablename)
      AND (table_schema = @dbname)
      AND (column_name = @columnname)
  ) > 0,
  "SELECT 1",
  "ALTER TABLE risk_status ADD COLUMN snapshot_marks FLOAT DEFAULT NULL"
));
PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;


-- Add index for analysis_id
CREATE INDEX IF NOT EXISTS idx_analysis ON risk_status(analysis_id);

-- Add Foreign Key for analysis_id safely
SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
    WHERE
      (table_name = 'risk_status')
      AND (table_schema = @dbname)
      AND (constraint_name = 'fk_risk_analysis')
  ) > 0,
  "SELECT 1",
  "ALTER TABLE risk_status ADD CONSTRAINT fk_risk_analysis FOREIGN KEY (analysis_id) REFERENCES analysis_history(analysis_id) ON DELETE CASCADE"
));
PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;
