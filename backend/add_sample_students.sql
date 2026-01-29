-- SQL Script to add sample students (Fixed for phpMyAdmin)
-- Run this entire script in the SQL tab

-- 1. Ensure FAC001 exists (Faculty/Mentor)
INSERT IGNORE INTO users (reg_id, name, email, password, role, status)
VALUES ('FAC001', 'Faculty Mentor', 'fac001@example.com', '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'faculty', 'active');

-- 2. Insert Student 1: Karthik (High Risk)
INSERT IGNORE INTO students (reg_no, name, email, phone, parent_phone, parent_email, mentor_id, department)
SELECT 'STU001', 'Karthik', 'karthik@example.com', '9876543210', '6304844712', 'karthik.parent@example.com', user_id, 'Computer Science'
FROM users WHERE reg_id = 'FAC001' LIMIT 1;

-- 3. Insert Student 2: Dinesh (Safe)
INSERT IGNORE INTO students (reg_no, name, email, phone, parent_phone, parent_email, mentor_id, department)
SELECT 'STU002', 'Dinesh', 'dinesh@example.com', '9876543211', '9876543212', 'dinesh.parent@example.com', user_id, 'Computer Science'
FROM users WHERE reg_id = 'FAC001' LIMIT 1;

-- 4. Enroll Students in a Course (Assuming first course found)
INSERT INTO course_students (student_id, course_id, enrolled_at)
SELECT s.student_id, c.course_id, NOW()
FROM students s
JOIN courses c
WHERE s.reg_no IN ('STU001', 'STU002')
AND NOT EXISTS (SELECT 1 FROM course_students cs WHERE cs.student_id = s.student_id AND cs.course_id = c.course_id)
LIMIT 2; 

-- 5. Add Academic Records (Constraint check to avoid dupes)
-- Deleting old records for these students to ensure fresh data
DELETE FROM academic_records WHERE student_id IN (SELECT student_id FROM students WHERE reg_no IN ('STU001', 'STU002'));

INSERT INTO academic_records (student_id, course_id, attendance, marks, attempts, fee_paid)
SELECT s.student_id, c.course_id, 65.0, 45.0, 2, 0 -- High Risk Data
FROM students s
JOIN courses c
WHERE s.reg_no = 'STU001' LIMIT 1;

INSERT INTO academic_records (student_id, course_id, attendance, marks, attempts, fee_paid)
SELECT s.student_id, c.course_id, 95.0, 88.0, 0, 1 -- Safe Data
FROM students s
JOIN courses c
WHERE s.reg_no = 'STU002' LIMIT 1;

-- 6. Add Risk Status
DELETE FROM risk_status WHERE student_id IN (SELECT student_id FROM students WHERE reg_no IN ('STU001', 'STU002'));

INSERT INTO risk_status (student_id, course_id, risk_level, risk_score, risk_factors, calculated_at)
SELECT s.student_id, c.course_id, 'HIGH', 75.0, '{"attendance": {"value": 65, "status": "HIGH"}, "marks": {"value": 45, "status": "HIGH"}, "attempts": {"value": 2, "status": "MEDIUM"}, "fee": {"value": "Unpaid", "status": "MEDIUM"}}', NOW()
FROM students s
JOIN courses c
WHERE s.reg_no = 'STU001' LIMIT 1;

INSERT INTO risk_status (student_id, course_id, risk_level, risk_score, risk_factors, calculated_at)
SELECT s.student_id, c.course_id, 'SAFE', 5.0, '{"attendance": {"value": 95, "status": "SAFE"}, "marks": {"value": 88, "status": "LOW"}, "attempts": {"value": 0, "status": "SAFE"}, "fee": {"value": "Paid", "status": "SAFE"}}', NOW()
FROM students s
JOIN courses c
WHERE s.reg_no = 'STU002' LIMIT 1;

SELECT 'Successfully added Karthik (High Risk) and Dinesh (Safe)' as status;
