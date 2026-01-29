-- ================================================
-- AI Student Grouping Feature - Database Migration
-- Run this in phpMyAdmin
-- ================================================

USE edupredict;

-- Student Groups Table
CREATE TABLE IF NOT EXISTS student_groups (
    id INT AUTO_INCREMENT PRIMARY KEY,
    course_id INT NOT NULL,
    group_name VARCHAR(50) NOT NULL,
    group_mode VARCHAR(20) DEFAULT 'balanced',
    avg_risk_score FLOAT DEFAULT 0,
    created_by INT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
    FOREIGN KEY (created_by) REFERENCES users(user_id) ON DELETE CASCADE
);

-- Group Members Table
CREATE TABLE IF NOT EXISTS student_group_members (
    id INT AUTO_INCREMENT PRIMARY KEY,
    group_id INT NOT NULL,
    student_id INT NOT NULL,
    FOREIGN KEY (group_id) REFERENCES student_groups(id) ON DELETE CASCADE,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    UNIQUE KEY unique_member (group_id, student_id)
);
