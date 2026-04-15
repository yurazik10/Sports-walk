<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/helpers.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$input = readJsonBody();
$userId = (int)$authUser['id'];
$query = trim((string)($input['query'] ?? ''));
$limit = isset($input['limit']) ? (int)$input['limit'] : 20;
$limit = max(1, min(50, $limit));

if ($query === '') {
    respondJson(array("success" => true, "users" => array()));
}

$userSelect = friendshipUserSelect($pdo);
$hasCity = columnExists($pdo, 'users', 'city');

if (tableExists($pdo, 'friendships')) {
    $stmt = $pdo->prepare("
        SELECT
            $userSelect,
            CASE
                WHEN f.id IS NULL THEN 'NONE'
                WHEN f.status = 'ACCEPTED' THEN 'ACCEPTED'
                WHEN f.status = 'BLOCKED' THEN 'BLOCKED'
                WHEN f.status = 'DECLINED' THEN 'DECLINED'
                WHEN f.status = 'PENDING' AND f.requester_id = ? THEN 'OUTGOING_PENDING'
                WHEN f.status = 'PENDING' AND f.addressee_id = ? THEN 'INCOMING_PENDING'
                ELSE 'NONE'
            END AS relation_status
        FROM users u
        LEFT JOIN user_profiles p ON p.id = u.id
        LEFT JOIN friendships f
            ON ((f.requester_id = ? AND f.addressee_id = u.id)
             OR (f.requester_id = u.id AND f.addressee_id = ?))
        WHERE u.id <> ?
          AND (
              u.name LIKE ?
              OR u.email LIKE ?
              " . ($hasCity ? "OR COALESCE(u.city, '') LIKE ?" : "") . "
          )
        ORDER BY u.name ASC
        LIMIT $limit
    ");
    $search = '%' . $query . '%';
    $params = array($userId, $userId, $userId, $userId, $userId, $search, $search);
    if ($hasCity) $params[] = $search;
    $stmt->execute($params);
    $users = $stmt->fetchAll();
} else {
    $stmt = $pdo->prepare("
        SELECT
            $userSelect,
            'NONE' AS relation_status
        FROM users u
        LEFT JOIN user_profiles p ON p.id = u.id
        WHERE u.id <> ?
          AND (
              u.name LIKE ?
              OR u.email LIKE ?
              " . ($hasCity ? "OR COALESCE(u.city, '') LIKE ?" : "") . "
          )
        ORDER BY u.name ASC
        LIMIT $limit
    ");
    $search = '%' . $query . '%';
    $params = array($userId, $search, $search);
    if ($hasCity) $params[] = $search;
    $stmt->execute($params);
    $users = $stmt->fetchAll();
}

respondJson(array("success" => true, "users" => $users));
