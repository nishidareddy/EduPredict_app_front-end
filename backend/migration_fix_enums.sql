-- ================================================
-- EduPredict Database Migration - Fix Counselling Status ENUM
-- Run this in phpMyAdmin to add missing status values
-- ================================================

-- Add 'failed' and 'scheduled' to counselling_sessions status ENUM
ALTER TABLE counselling_sessions 
MODIFY COLUMN status ENUM('requested', 'pending', 'scheduled', 'completed', 'rejected', 'failed') 
DEFAULT 'requested';

-- Add course_id column if it doesn't exist (some versions may be missing it)
-- This is idempotent - run it safely even if column exists

-- First check if column exists before adding
SET @dbname = DATABASE();
SET @tablename = 'counselling_sessions';
SET @columnname = 'course_id';

SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = @dbname
    AND TABLE_NAME = @tablename
    AND COLUMN_NAME = @columnname
  ) > 0,
  'SELECT 1',
  'ALTER TABLE counselling_sessions ADD COLUMN course_id INT NULL AFTER mentor_id'
));

PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;

-- Add 'error' type to notifications table if missing
ALTER TABLE notifications 
MODIFY COLUMN type ENUM('info', 'warning', 'alert', 'error') 
DEFAULT 'info';
