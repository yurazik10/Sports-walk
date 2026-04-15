<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/helpers.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$userId = (int)$authUser['id'];

if (!tableExists($pdo, 'friendships')) {
    respondJson(array(
        "success" => true,
        "friends" => array(),
        "incoming" => array(),
        "outgoing" => array()
    ));
}

$userSelect = friendshipUserSelect($pdo);

$friendsStmt = $pdo->prepare("
    SELECT $userSelect
    FROM friendships f
    JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
    LEFT JOIN user_profiles p ON p.id = u.id
    WHERE (f.requester_id = ? OR f.addressee_id = ?)
      AND f.status = 'ACCEPTED'
    ORDER BY u.name ASC
");
$friendsStmt->execute(array($userId, $userId, $userId));
$friends = $friendsStmt->fetchAll();

$incomingStmt = $pdo->prepare("
    SELECT $userSelect
    FROM friendships f
    JOIN users u ON u.id = f.requester_id
    LEFT JOIN user_profiles p ON p.id = u.id
    WHERE f.addressee_id = ?
      AND f.status = 'PENDING'
    ORDER BY f.created_at DESC
");
$incomingStmt->execute(array($userId));
$incoming = $incomingStmt->fetchAll();

$outgoingStmt = $pdo->prepare("
    SELECT $userSelect
    FROM friendships f
    JOIN users u ON u.id = f.addressee_id
    LEFT JOIN user_profiles p ON p.id = u.id
    WHERE f.requester_id = ?
      AND f.status = 'PENDING'
    ORDER BY f.created_at DESC
");
$outgoingStmt->execute(array($userId));
$outgoing = $outgoingStmt->fetchAll();

respondJson(array(
    "success" => true,
    "friends" => $friends,
    "incoming" => $incoming,
    "outgoing" => $outgoing
));
