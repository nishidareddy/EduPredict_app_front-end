-- ================================================
-- Migration: Multi-Course Counselling Support
-- ================================================

USE edupredict;

CREATE TABLE IF NOT EXISTS counselling_session_courses (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    course_id INT NOT NULL,
    risk_level VARCHAR(20),
    request_reason TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES counselling_sessions(session_id) ON DELETE CASCADE,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
    UNIQUE KEY unique_session_course (session_id, course_id)
);

-- Optional: Migrate existing data
-- This is tricky because we don't know the risk_level/reason for existing sessions easily without joins,
-- but we can at least link them.
INSERT IGNORE INTO counselling_session_courses (session_id, course_id, risk_level, request_reason)
SELECT session_id, course_id, 'UNKNOWN', request_reason FROM counselling_sessions WHERE course_id IS NOT NULL;
