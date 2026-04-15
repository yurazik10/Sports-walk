<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/helpers.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$input = readJsonBody();
$currentUserId = (int)$authUser['id'];
$otherUserId = isset($input['user_id']) ? (int)$input['user_id'] : 0;

if (!tableExists($pdo, 'friendships')) {
    respondJson(array("success" => false, "error" => "Friendships table not found"), 500);
}

if ($otherUserId <= 0) {
    respondJson(array("success" => false, "error" => "user_id is required"), 422);
}
if ($otherUserId === $currentUserId) {
    respondJson(array("success" => false, "error" => "Некорректный пользователь"), 422);
}

$del = $pdo->prepare("
    DELETE FROM friendships
    WHERE ((requester_id = ? AND addressee_id = ?)
        OR (requester_id = ? AND addressee_id = ?))
      AND status IN ('ACCEPTED', 'PENDING', 'DECLINED')
    LIMIT 1
");
$del->execute(array($currentUserId, $otherUserId, $otherUserId, $currentUserId));

if ($del->rowCount() === 0) {
    respondJson(array("success" => false, "error" => "Связь не найдена"), 404);
}

respondJson(array("success" => true));
