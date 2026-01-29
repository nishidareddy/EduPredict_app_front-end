<?php
/**
 * EduPredict - Notifications API
 * Get notifications for a user
 * 
 * GET /notifications.php?user_id=X
 */

require_once 'db.php';

header('Content-Type: application/json');

$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'GET') {
    $user_id = isset($_GET['user_id']) ? intval($_GET['user_id']) : 0;
    $filter = isset($_GET['filter']) ? $_GET['filter'] : 'all'; // 'all', 'unread', 'read'
    
    if (empty($user_id)) {
        echo json_encode(['status' => 'error', 'message' => 'User ID is required']);
        exit;
    }
    
    $query = "SELECT * FROM notifications WHERE user_id = ?";
    if ($filter === 'unread') {
        $query .= " AND (is_read = 0 OR is_read IS NULL)";
    } else if ($filter === 'read') {
        $query .= " AND is_read = 1";
    }
    $query .= " ORDER BY created_at DESC";
    
    $stmt = $conn->prepare($query);
    $stmt->bind_param("i", $user_id);
    $stmt->execute();
    $result = $stmt->get_result();
    $notifications = $result->fetch_all(MYSQLI_ASSOC);
    
    echo json_encode([
        'status' => 'success',
        'data' => $notifications,
        'count' => count($notifications)
    ]);
    
} else if ($method === 'POST') {
    // Batch actions
    $action = isset($_POST['action']) ? $_POST['action'] : '';
    $user_id = isset($_POST['user_id']) ? intval($_POST['user_id']) : 0;
    
    if (empty($user_id)) {
        echo json_encode(['status' => 'error', 'message' => 'User ID is required']);
        exit;
    }
    
    switch ($action) {
        case 'read_all':
            $stmt = $conn->prepare("UPDATE notifications SET is_read = 1 WHERE user_id = ?");
            $stmt->bind_param("i", $user_id);
            $stmt->execute();
            echo json_encode(['status' => 'success', 'message' => 'All notifications marked as read']);
            break;
            
        case 'clear_all':
            $stmt = $conn->prepare("DELETE FROM notifications WHERE user_id = ?");
            $stmt->bind_param("i", $user_id);
            $stmt->execute();
            echo json_encode(['status' => 'success', 'message' => 'All notifications cleared']);
            break;
            
        case 'delete_selected':
            $ids = isset($_POST['ids']) ? $_POST['ids'] : '';
            if (empty($ids)) {
                echo json_encode(['status' => 'error', 'message' => 'No IDs provided']);
                exit;
            }
            // Sanitize IDs
            $id_array = array_map('intval', explode(',', $ids));
            $id_list = implode(',', $id_array);
            $stmt = $conn->prepare("DELETE FROM notifications WHERE id IN ($id_list) AND user_id = ?");
            $stmt->bind_param("i", $user_id);
            $stmt->execute();
            echo json_encode(['status' => 'success', 'message' => 'Selected notifications deleted', 'deleted' => $stmt->affected_rows]);
            break;
            
        case 'mark_read':
            $notification_id = isset($_POST['notification_id']) ? intval($_POST['notification_id']) : 0;
            if ($notification_id > 0) {
                $stmt = $conn->prepare("UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?");
                $stmt->bind_param("ii", $notification_id, $user_id);
                $stmt->execute();
                echo json_encode(['status' => 'success', 'message' => 'Notification marked as read']);
            } else {
                echo json_encode(['status' => 'error', 'message' => 'Notification ID required']);
            }
            break;
            
        default:
            echo json_encode(['status' => 'error', 'message' => 'Invalid action']);
    }
    
} else {
    echo json_encode(['status' => 'error', 'message' => 'Invalid request method: ' . $method]);
}
?>
