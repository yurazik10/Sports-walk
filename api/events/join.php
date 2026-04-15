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
    SELECT id, max_participants, status, creator_user_id
    FROM events
    WHERE id = ?
    LIMIT 1
");
$eventStmt->execute(array($eventId));
$event = $eventStmt->fetch();

if (!$event) {
    respondJson(array("success" => false, "error" => "Event not found"), 404);
}
if ($event['status'] !== 'PLANNED') {
    respondJson(array("success" => false, "error" => "Only planned events can be joined"), 422);
}

$alreadyStmt = $pdo->prepare("SELECT 1 FROM event_participants WHERE event_id = ? AND user_id = ? LIMIT 1");
$alreadyStmt->execute(array($eventId, (int)$user['id']));
if ($alreadyStmt->fetch()) {
    respondJson(array("success" => false, "error" => "User already joined this event"), 409);
}

$cntStmt = $pdo->prepare("SELECT COUNT(DISTINCT user_id) AS c FROM event_participants WHERE event_id = ?");
$cntStmt->execute(array($eventId));
$count = (int)$cntStmt->fetch()['c'];
if ($count >= (int)$event['max_participants']) {
    respondJson(array("success" => false, "error" => "No free places"), 409);
}

$ins = $pdo->prepare("INSERT INTO event_participants (event_id, user_id) VALUES (?, ?)");
$ins->execute(array($eventId, (int)$user['id']));

if (tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'total_entries')) {
    $setParts = array("total_entries = total_entries + 1");
    if (columnExists($pdo, 'user_profiles', 'score_points')) {
        $setParts[] = "score_points = score_points + 1";
    }
    $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
    $up->execute(array((int)$user['id']));
}

$participantsStmt = $pdo->prepare("SELECT COUNT(DISTINCT user_id) AS c FROM event_participants WHERE event_id = ?");
$participantsStmt->execute(array($eventId));
$participants = (int)$participantsStmt->fetch()['c'];

respondJson(array("success" => true, "participants_count" => $participants));
