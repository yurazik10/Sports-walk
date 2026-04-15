<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
syncEventsLifecycle($pdo);

$eventId = isset($input['event_id']) ? (int)$input['event_id'] : 0;
if ($eventId <= 0) {
    respondJson(array("success" => false, "error" => "event_id is required"), 422);
}

$eventStmt = $pdo->prepare("
    SELECT id, creator_user_id, status
    FROM events
    WHERE id = ?
    LIMIT 1
");
$eventStmt->execute(array($eventId));
$event = $eventStmt->fetch();

if (!$event) {
    respondJson(array("success" => false, "error" => "Event not found"), 404);
}
if ((int)$event['creator_user_id'] !== (int)$user['id']) {
    respondJson(array("success" => false, "error" => "Only host can delete event"), 403);
}
if ($event['status'] !== 'PLANNED') {
    respondJson(array("success" => false, "error" => "Only planned events can be deleted"), 422);
}

$participantsStmt = $pdo->prepare("SELECT DISTINCT user_id FROM event_participants WHERE event_id = ?");
$participantsStmt->execute(array($eventId));
$participants = $participantsStmt->fetchAll(PDO::FETCH_COLUMN);

$pdo->beginTransaction();
try {
    if (!empty($participants) && tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'total_entries')) {
        $setParts = array("total_entries = GREATEST(total_entries - 1, 0)");
        if (columnExists($pdo, 'user_profiles', 'score_points')) {
            $setParts[] = "score_points = GREATEST(score_points - 1, 0)";
        }
        $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
        foreach ($participants as $userIdRaw) {
            $userId = (int)$userIdRaw;
            if ($userId <= 0) continue;
            $up->execute(array($userId));
        }
    }

    $deleteEvent = $pdo->prepare("DELETE FROM events WHERE id = ?");
    $deleteEvent->execute(array($eventId));

    $pdo->commit();
} catch (Exception $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    respondJson(array("success" => false, "error" => "Failed to delete event"), 500);
}

respondJson(array("success" => true));

