-- ================================================================
-- COMPLETE DATABASE VERIFICATION - RUN ALL QUERIES IN ORDER
-- ================================================================

-- ================================================================
-- TABLE 1: STUDENTS
-- ================================================================
SELECT '=== STUDENTS TABLE ===' as section;

-- 1a. Total count
SELECT 'Total Students:' as metric, COUNT(*) as count FROM students;

-- 1b. Check for duplicate reg_no
SELECT 'Duplicate reg_no (SHOULD BE EMPTY):' as check_type;
SELECT reg_no, COUNT(*) as cnt 
FROM students 
GROUP BY reg_no 
HAVING COUNT(*) > 1;

-- 1c. Sample data (first 5)
SELECT 'Sample Students:' as info;
SELECT student_id, reg_no, name, department, mentor_id 
FROM students 
LIMIT 5;

-- ================================================================
-- TABLE 2: COURSES
-- ================================================================
SELECT '=== COURSES TABLE ===' as section;

SELECT course_id, course_name, faculty_id 
FROM courses 
ORDER BY course_id DESC;

-- ================================================================
-- TABLE 3: COURSE_STUDENTS (Enrollments)
-- ================================================================
SELECT '=== COURSE_STUDENTS TABLE ===' as section;

-- 3a. Total enrollments
SELECT 'Total Enrollments:' as metric, COUNT(*) as count FROM course_students;

-- 3b. Check for duplicate enrollments
SELECT 'Duplicate Enrollments (SHOULD BE EMPTY):' as check_type;
SELECT course_id, student_id, COUNT(*) as cnt 
FROM course_students 
GROUP BY course_id, student_id 
HAVING COUNT(*) > 1;

-- 3c. Enrollments per course
SELECT 'Enrollments Per Course:' as info;
SELECT 
    c.course_id, 
    c.course_name, 
    COUNT(DISTINCT cs.student_id) as enrolled_students
FROM courses c
LEFT JOIN course_students cs ON cs.course_id = c.course_id
GROUP BY c.course_id, c.course_name
ORDER BY c.course_id DESC;

-- ================================================================
-- TABLE 4: ACADEMIC_RECORDS
-- ================================================================
SELECT '=== ACADEMIC_RECORDS TABLE ===' as section;

-- 4a. Total records
SELECT 'Total Academic Records:' as metric, COUNT(*) as count FROM academic_records;

-- 4b. Check for duplicate records
SELECT 'Duplicate Records (SHOULD BE EMPTY):' as check_type;
SELECT student_id, course_id, COUNT(*) as cnt 
FROM academic_records 
GROUP BY student_id, course_id 
HAVING COUNT(*) > 1;

-- 4c. Records per course with averages
SELECT 'Records Per Course:' as info;
SELECT 
    ar.course_id,
    c.course_name,
    COUNT(*) as record_count,
    ROUND(AVG(ar.attendance), 2) as avg_attendance,
    ROUND(AVG(ar.marks), 2) as avg_marks
FROM academic_records ar
JOIN courses c ON c.course_id = ar.course_id
GROUP BY ar.course_id, c.course_name
ORDER BY ar.course_id DESC;

-- 4d. Sample academic records
SELECT 'Sample Academic Records (Course 17):' as info;
SELECT ar.record_id, ar.student_id, s.reg_no, ar.attendance, ar.marks
FROM academic_records ar
JOIN students s ON s.student_id = ar.student_id
WHERE ar.course_id = 17
LIMIT 10;

-- ================================================================
-- TABLE 5: RISK_STATUS
-- ================================================================
SELECT '=== RISK_STATUS TABLE ===' as section;

-- 5a. Total entries
SELECT 'Total Risk Entries:' as metric, COUNT(*) as count FROM risk_status;

-- 5b. Distinct analysis runs
SELECT 'Analysis Runs:' as info;
SELECT DISTINCT analysis_id FROM risk_status ORDER BY analysis_id DESC LIMIT 10;

-- 5c. Risk per course per analysis
SELECT 'Risk Entries Per Course/Analysis:' as info;
SELECT 
    course_id,
    analysis_id,
    COUNT(*) as entries,
    SUM(CASE WHEN risk_level = 'HIGH' THEN 1 ELSE 0 END) as high_risk,
    SUM(CASE WHEN risk_level = 'MEDIUM' THEN 1 ELSE 0 END) as medium_risk,
    SUM(CASE WHEN risk_level = 'LOW' THEN 1 ELSE 0 END) as low_risk,
    SUM(CASE WHEN risk_level = 'SAFE' THEN 1 ELSE 0 END) as safe
FROM risk_status
GROUP BY course_id, analysis_id
ORDER BY course_id DESC, analysis_id DESC;

-- 5d. Check for duplicates within same analysis
SELECT 'Duplicate Risk Entries (SHOULD BE EMPTY):' as check_type;
SELECT student_id, course_id, analysis_id, COUNT(*) as cnt 
FROM risk_status 
GROUP BY student_id, course_id, analysis_id 
HAVING COUNT(*) > 1;

-- ================================================================
-- TABLE 6: ANALYSIS_HISTORY
-- ================================================================
SELECT '=== ANALYSIS_HISTORY TABLE ===' as section;

SELECT * FROM analysis_history ORDER BY analysis_id DESC;

-- ================================================================
-- INTEGRITY CHECK: CROSS-TABLE VALIDATION
-- ================================================================
SELECT '=== INTEGRITY CHECK ===' as section;

-- Students enrolled vs records created
SELECT 
    cs.course_id,
    c.course_name,
    COUNT(DISTINCT cs.student_id) as enrolled,
    (SELECT COUNT(*) FROM academic_records ar WHERE ar.course_id = cs.course_id) as records,
    CASE 
        WHEN COUNT(DISTINCT cs.student_id) = (SELECT COUNT(*) FROM academic_records ar WHERE ar.course_id = cs.course_id) 
        THEN 'OK' 
        ELSE 'MISMATCH' 
    END as status
FROM course_students cs
JOIN courses c ON c.course_id = cs.course_id
GROUP BY cs.course_id, c.course_name
ORDER BY cs.course_id DESC;

-- ================================================================
-- UNIQUE CONSTRAINTS CHECK
-- ================================================================
SELECT '=== UNIQUE CONSTRAINTS ===' as section;

-- Check what indexes exist
SELECT 'course_students indexes:' as info;
SHOW INDEX FROM course_students;

SELECT 'academic_records indexes:' as info;
SHOW INDEX FROM academic_records;

SELECT 'students indexes:' as info;
SHOW INDEX FROM students;

SELECT 'risk_status indexes:' as info;
SHOW INDEX FROM risk_status;

-- ================================================================
-- END OF VERIFICATION
-- ================================================================
SELECT 'VERIFICATION COMPLETE' as status;
