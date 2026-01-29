-- ================================================
-- ROLE ISOLATION FIX - Create mentor_mentees table
-- Run in phpMyAdmin
-- ================================================

USE edupredict;

-- ================================================
-- 1. Create mentor_mentees table (MENTOR-OWNED DATA)
-- This is separate from students table
-- ================================================
CREATE TABLE IF NOT EXISTS mentor_mentees (
    id INT AUTO_INCREMENT PRIMARY KEY,
    mentor_id INT NOT NULL,
    student_id INT NOT NULL,
    added_by ENUM('mentor', 'system') DEFAULT 'mentor',
    added_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (mentor_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    UNIQUE KEY unique_mentor_student (mentor_id, student_id)
);

-- ================================================
-- 2. Migrate existing mentor_id relationships
-- Copy existing students.mentor_id to mentor_mentees
-- ================================================
INSERT IGNORE INTO mentor_mentees (mentor_id, student_id, added_by)
SELECT mentor_id, student_id, 'system'
FROM students
WHERE mentor_id IS NOT NULL AND mentor_id > 0;

-- ================================================
-- 3. Remove mentor_id from students table (OPTIONAL)
-- DO NOT RUN THIS until you verify mentor_mentees has data
-- ================================================
-- ALTER TABLE students DROP COLUMN mentor_id;
