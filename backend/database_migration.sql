-- ================================================
-- EduPredict Database Migration Script
-- Run this if you already have an existing database
-- to add the new columns and tables
-- ================================================

-- Add test_scores column to academic_records if not exists
ALTER TABLE academic_records ADD COLUMN IF NOT EXISTS test_scores JSON;

-- Add risk_score and risk_factors columns to risk_status if not exists  
ALTER TABLE risk_status ADD COLUMN IF NOT EXISTS risk_score FLOAT DEFAULT 0;
ALTER TABLE risk_status ADD COLUMN IF NOT EXISTS risk_factors TEXT;
ALTER TABLE risk_status ADD COLUMN IF NOT EXISTS calculated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

-- Update counselling_sessions table with additional columns
ALTER TABLE counselling_sessions ADD COLUMN IF NOT EXISTS course_id INT;
ALTER TABLE counselling_sessions ADD COLUMN IF NOT EXISTS risk_level VARCHAR(20);
ALTER TABLE counselling_sessions ADD COLUMN IF NOT EXISTS rejection_reason TEXT;

-- Add foreign key for course_id if it doesn't exist (MySQL safe way)
-- ALTER TABLE counselling_sessions ADD FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE;

-- Create notifications table for tracking email/SMS notifications
CREATE TABLE IF NOT EXISTS notification_log (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT,
    type VARCHAR(50),
    recipient VARCHAR(255),
    student_id INT,
    message TEXT,
    status VARCHAR(20) DEFAULT 'pending',
    sent_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE
);
