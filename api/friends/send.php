<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/helpers.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$input = readJsonBody();
$fromUserId = (int)$authUser['id'];
$targetUserId = isset($input['target_user_id']) ? (int)$input['target_user_id'] : 0;

if (!tableExists($pdo, 'friendships')) {
    respondJson(array("success" => false, "error" => "Friendships table not found"), 500);
}

if ($targetUserId <= 0) {
    respondJson(array("success" => false, "error" => "target_user_id is required"), 422);
}
if ($targetUserId === $fromUserId) {
    respondJson(array("success" => false, "error" => "Нельзя добавить себя"), 422);
}

$userStmt = $pdo->prepare("SELECT id FROM users WHERE id = ? LIMIT 1");
$userStmt->execute(array($targetUserId));
if (!$userStmt->fetch()) {
    respondJson(array("success" => false, "error" => "Пользователь не найден"), 404);
}

$existing = findFriendshipRow($pdo, $fromUserId, $targetUserId);
if ($existing) {
    $status = normalizeFriendshipStatus((string)$existing['status']);
    $requester = (int)$existing['requester_id'];
    $addressee = (int)$existing['addressee_id'];

    if ($status === 'ACCEPTED') {
        respondJson(array("success" => false, "error" => "Вы уже в друзьях"), 409);
    }
    if ($status === 'BLOCKED') {
        respondJson(array("success" => false, "error" => "Операция недоступна"), 409);
    }
    if ($status === 'PENDING') {
        if ($requester === $fromUserId && $addressee === $targetUserId) {
            respondJson(array("success" => false, "error" => "Заявка уже отправлена"), 409);
        }
        respondJson(array("success" => false, "error" => "У вас есть входящая заявка от этого пользователя"), 409);
    }

    $upd = $pdo->prepare("
        UPDATE friendships
        SET requester_id = ?, addressee_id = ?, status = 'PENDING', updated_at = NOW()
        WHERE id = ?
    ");
    $upd->execute(array($fromUserId, $targetUserId, (int)$existing['id']));
    respondJson(array("success" => true));
}

$ins = $pdo->prepare("
    INSERT INTO friendships (requester_id, addressee_id, status)
    VALUES (?, ?, 'PENDING')
");
$ins->execute(array($fromUserId, $targetUserId));

respondJson(array("success" => true));
