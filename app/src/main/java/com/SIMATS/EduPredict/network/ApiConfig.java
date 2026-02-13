package com.SIMATS.EduPredict.network;

/**
 * API Configuration - Contains all backend API endpoints
 * Update BASE_URL when deploying to production
 */
public class ApiConfig {

    // Base URL - Change this to your server IP/domain
    // For Android Emulator: use "http://10.0.2.2/edupredict_backend/"
    // For Physical Device: use your computer's WiFi IP (run 'ipconfig' in CMD)
    // Current setting - make sure this matches your computer's IP! 10.171.183.133
    public static final String BASE_URL = "http://14.139.187.229:8081/oct/spic_730/edupredict/";

    // ========== Authentication ==========
    public static final String LOGIN = BASE_URL + "login.php";
    public static final String CHANGE_PASSWORD = BASE_URL + "change_password.php";

    // ========== Admin APIs ==========
    public static final String ADMIN_DASHBOARD = BASE_URL + "admin_dashboard.php";
    public static final String ADMIN_LIST_USERS = BASE_URL + "admin_list_users.php";
    public static final String ADMIN_ADD_USER = BASE_URL + "admin_add_user.php";
    public static final String ADMIN_TOGGLE_USER = BASE_URL + "admin_toggle_user.php";
    public static final String ADMIN_RESET_PASSWORD = BASE_URL + "admin_reset_password.php";
    public static final String ADMIN_DELETE_USER = BASE_URL + "admin_delete_user.php";
    public static final String RISK_RULES = BASE_URL + "risk_rules.php";

    // ========== Faculty APIs ==========
    public static final String FACULTY_DASHBOARD = BASE_URL + "faculty_dashboard.php";
    public static final String FACULTY_COURSES = BASE_URL + "faculty_courses.php";
    public static final String FACULTY_COURSE_STUDENTS = BASE_URL + "faculty_course_students.php";
    public static final String COURSE_STUDENTS = BASE_URL + "course_students.php";
    public static final String UPLOAD_CSV = BASE_URL + "upload_csv.php";
    public static final String RUN_ANALYSIS = BASE_URL + "run_analysis.php";
    public static final String FACULTY_COUNSELLING = BASE_URL + "faculty_counselling.php";
    public static final String REPORTS = BASE_URL + "reports.php";
    public static final String CREATE_GROUPS = BASE_URL + "create_groups.php";
    public static final String GET_GROUPS = BASE_URL + "get_groups.php";
    public static final String STUDENT_ACTIONS = BASE_URL + "student_actions.php";

    // ========== Mentor APIs ==========
    public static final String MENTOR_DASHBOARD = BASE_URL + "mentor_dashboard.php";
    public static final String MENTOR_MENTEES = BASE_URL + "mentor_mentees.php";
    public static final String COUNSELLING = BASE_URL + "counselling.php";

    // ========== Shared APIs ==========
    public static final String NOTIFICATIONS = BASE_URL + "notifications.php";
    public static final String DELETE_COUNSELLING = BASE_URL + "delete_counselling.php";

    // ========== Request Timeout (milliseconds) ==========
    public static final int REQUEST_TIMEOUT = 30000; // 30 seconds
}
