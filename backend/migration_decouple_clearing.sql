-- Migration: Decouple Session Clearing Logic
-- This adds flags to track whether a session has been cleared by a specific role.

ALTER TABLE counselling_sessions 
ADD COLUMN mentor_cleared TINYINT(1) DEFAULT 0,
ADD COLUMN faculty_cleared TINYINT(1) DEFAULT 0;

-- Optional: Indexing for performance
CREATE INDEX idx_mentor_cleared ON counselling_sessions(mentor_id, mentor_cleared);
CREATE INDEX idx_faculty_cleared ON counselling_sessions(course_id, faculty_cleared);
