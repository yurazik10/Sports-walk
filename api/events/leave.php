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

$eventStmt = $pdo->prepare("SELECT id, creator_user_id, status FROM events WHERE id = ? LIMIT 1");
$eventStmt->execute(array($eventId));
$event = $eventStmt->fetch();

if (!$event) {
    respondJson(array("success" => false, "error" => "Event not found"), 404);
}
if ($event['status'] !== 'PLANNED') {
    respondJson(array("success" => false, "error" => "Only planned events can be left"), 422);
}
if ((int)$event['creator_user_id'] === (int)$user['id']) {
    respondJson(array("success" => false, "error" => "Host cannot leave own event. Use delete event."), 422);
}

$existsStmt = $pdo->prepare("SELECT 1 FROM event_participants WHERE event_id = ? AND user_id = ? LIMIT 1");
$existsStmt->execute(array($eventId, (int)$user['id']));
if (!$existsStmt->fetch()) {
    respondJson(array("success" => false, "error" => "User is not joined"), 409);
}

$del = $pdo->prepare("DELETE FROM event_participants WHERE event_id = ? AND user_id = ?");
$del->execute(array($eventId, (int)$user['id']));

if (tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'total_entries')) {
    $setParts = array("total_entries = GREATEST(total_entries - 1, 0)");
    if (columnExists($pdo, 'user_profiles', 'score_points')) {
        $setParts[] = "score_points = GREATEST(score_points - 1, 0)";
    }
    $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
    $up->execute(array((int)$user['id']));
}

$countStmt = $pdo->prepare("SELECT COUNT(DISTINCT user_id) AS c FROM event_participants WHERE event_id = ?");
$countStmt->execute(array($eventId));
$count = (int)$countStmt->fetch()['c'];
if ($count === 0) {
    $removeEvent = $pdo->prepare("DELETE FROM events WHERE id = ?");
    $removeEvent->execute(array($eventId));
}

respondJson(array("success" => true, "participants_count" => $count));
