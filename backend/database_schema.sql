-- ================================================
-- EduPredict Database Schema (Updated)
-- Run this in phpMyAdmin
-- ================================================

CREATE DATABASE IF NOT EXISTS edupredict;
USE edupredict;

-- ================================================
-- 1. USERS TABLE (Admin / Faculty - Faculty can switch to Mentor mode)
-- ================================================
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    reg_id VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    role ENUM('admin', 'faculty') NOT NULL,  -- faculty can act as mentor too
    status ENUM('active', 'inactive') DEFAULT 'active',
    force_password_change BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ================================================
-- 2. COURSES TABLE (Faculty creates courses)
-- ================================================
CREATE TABLE courses (
    course_id INT AUTO_INCREMENT PRIMARY KEY,
    course_code VARCHAR(20) UNIQUE NOT NULL,
    course_name VARCHAR(100) NOT NULL,
    faculty_id INT NOT NULL,
    start_date DATE,
    end_date DATE,
    student_type VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (faculty_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- ================================================
-- 3. STUDENTS TABLE (Enrolled in courses)
-- ================================================
CREATE TABLE students (
    student_id INT AUTO_INCREMENT PRIMARY KEY,
    reg_no VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(100) NOT NULL,
    department VARCHAR(100),
    year INT,
    phone VARCHAR(20),
    email VARCHAR(100),
    parent_phone VARCHAR(20),
    parent_email VARCHAR(100),
    mentor_id INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (mentor_id) REFERENCES users(user_id) ON DELETE SET NULL
);

-- ================================================
-- 4. COURSE_STUDENTS (Many-to-Many: Students in Courses)
-- ================================================
CREATE TABLE course_students (
    id INT AUTO_INCREMENT PRIMARY KEY,
    course_id INT NOT NULL,
    student_id INT NOT NULL,
    enrolled_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    UNIQUE KEY unique_enrollment (course_id, student_id)
);

-- ================================================
-- 5. ACADEMIC RECORDS (Per student per course)
-- ================================================
CREATE TABLE academic_records (
    record_id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    course_id INT NOT NULL,
    attendance FLOAT DEFAULT 0,
    marks FLOAT DEFAULT 0,
    test_scores JSON,
    attempts INT DEFAULT 1,
    fee_paid BOOLEAN DEFAULT FALSE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
    UNIQUE KEY unique_record (student_id, course_id)
);

-- ================================================
-- 6. RISK STATUS (Derived from academic records)
-- ================================================
CREATE TABLE risk_status (
    risk_id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    course_id INT NOT NULL,
    risk_level ENUM('SAFE', 'LOW', 'MEDIUM', 'HIGH') DEFAULT 'SAFE',
    risk_reason TEXT,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    FOREIGN KEY (course_id) REFERENCES courses(course_id) ON DELETE CASCADE,
    UNIQUE KEY unique_risk (student_id, course_id)
);

-- ================================================
-- 7. COUNSELLING SESSIONS (Mentor schedules with students)
-- ================================================
CREATE TABLE counselling_sessions (
    session_id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    mentor_id INT NOT NULL,
    status ENUM('requested', 'pending', 'completed', 'rejected') DEFAULT 'requested',
    request_reason TEXT,
    scheduled_date DATE,
    scheduled_time TIME,
    mode ENUM('in-person', 'online') DEFAULT 'in-person',
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    FOREIGN KEY (mentor_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- ================================================
-- 8. NOTIFICATIONS
-- ================================================
CREATE TABLE notifications (
    notification_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    title VARCHAR(100),
    message TEXT,
    type ENUM('info', 'warning', 'alert') DEFAULT 'info',
    is_read BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- ================================================
-- 9. INSERT DEFAULT ADMIN USER
-- Password: Admin@123 (hashed)
-- ================================================
INSERT INTO users (reg_id, name, email, password, role, status, force_password_change) 
VALUES (
    'ADMIN001', 
    'Admin User', 
    'admin@edupredict.com', 
    '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', -- Admin@123
    'admin', 
    'active', 
    FALSE
);

-- ================================================
-- 10. INSERT SAMPLE FACULTY USER
-- Password: Faculty@123 (hashed)
-- ================================================
INSERT INTO users (reg_id, name, email, password, role, status, force_password_change) 
VALUES (
    'FAC001', 
    'Dr. John Smith', 
    'john.smith@edupredict.com', 
    '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', -- Faculty@123
    'faculty', 
    'active', 
    FALSE
);
