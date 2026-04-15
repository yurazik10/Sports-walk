<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/helpers.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$input = readJsonBody();
$currentUserId = (int)$authUser['id'];
$fromUserId = isset($input['from_user_id']) ? (int)$input['from_user_id'] : 0;
$action = strtolower(trim((string)($input['action'] ?? 'accept')));

if (!tableExists($pdo, 'friendships')) {
    respondJson(array("success" => false, "error" => "Friendships table not found"), 500);
}

if ($fromUserId <= 0) {
    respondJson(array("success" => false, "error" => "from_user_id is required"), 422);
}
if (!in_array($action, array('accept', 'decline'), true)) {
    respondJson(array("success" => false, "error" => "action must be accept or decline"), 422);
}

$stmt = $pdo->prepare("
    SELECT id
    FROM friendships
    WHERE requester_id = ?
      AND addressee_id = ?
      AND status = 'PENDING'
    LIMIT 1
");
$stmt->execute(array($fromUserId, $currentUserId));
$row = $stmt->fetch();

if (!$row) {
    respondJson(array("success" => false, "error" => "Входящая заявка не найдена"), 404);
}

$newStatus = $action === 'accept' ? 'ACCEPTED' : 'DECLINED';
$upd = $pdo->prepare("
    UPDATE friendships
    SET status = ?, updated_at = NOW()
    WHERE id = ?
");
$upd->execute(array($newStatus, (int)$row['id']));

respondJson(array("success" => true, "status" => $newStatus));
