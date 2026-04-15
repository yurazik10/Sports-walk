<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();

$eventId = isset($input['event_id']) ? (int)$input['event_id'] : 0;
$meetingTime = trim((string)($input['meeting_time'] ?? ''));
$meetingAddress = trim((string)($input['meeting_address'] ?? ''));

if ($eventId <= 0 || $meetingTime === '' || $meetingAddress === '') {
    respondJson(array("success" => false, "error" => "event_id, meeting_time, meeting_address are required"), 422);
}
if (!tableExists($pdo, 'walk_together_sessions')) {
    respondJson(array("success" => false, "error" => "walk_together_sessions table is missing. Apply backend upgrade SQL first."), 500);
}

$parsed = date_create($meetingTime);
if (!$parsed) {
    respondJson(array("success" => false, "error" => "Invalid meeting_time format"), 422);
}

$stmt = $pdo->prepare("
    INSERT INTO walk_together_sessions (event_id, user_id, meeting_time, meeting_address)
    VALUES (?, ?, ?, ?)
");
$stmt->execute(array(
    $eventId,
    (int)$user['id'],
    $parsed->format('Y-m-d H:i:s'),
    $meetingAddress
));

respondJson(array("success" => true));
