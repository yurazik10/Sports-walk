<?php
require_once __DIR__ . '/../config/common.php';

function friendshipUserSelect(PDO $pdo): string {
    $hasCity = columnExists($pdo, 'users', 'city');
    $hasEmpathy = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'empathy_points');
    $hasReliability = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'reliability_points');
    $hasRating = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'rating');

    return "
        u.id,
        u.name,
        u.email,
        " . ($hasCity ? "u.city" : "NULL AS city") . ",
        u.avatar_url,
        " . ($hasEmpathy ? "COALESCE(p.empathy_points, 0)" : "0") . " AS empathy_points,
        " . ($hasReliability ? "COALESCE(p.reliability_points, 100)" : "100") . " AS reliability_points,
        " . ($hasRating ? "COALESCE(p.rating, 0)" : "0") . " AS rating
    ";
}

function findFriendshipRow(PDO $pdo, int $userA, int $userB): ?array {
    $stmt = $pdo->prepare("
        SELECT id, requester_id, addressee_id, status
        FROM friendships
        WHERE (requester_id = ? AND addressee_id = ?)
           OR (requester_id = ? AND addressee_id = ?)
        LIMIT 1
    ");
    $stmt->execute(array($userA, $userB, $userB, $userA));
    $row = $stmt->fetch();
    return $row ?: null;
}

function normalizeFriendshipStatus(string $value): string {
    $upper = strtoupper(trim($value));
    $allowed = array('PENDING', 'ACCEPTED', 'DECLINED', 'BLOCKED');
    return in_array($upper, $allowed, true) ? $upper : 'PENDING';
}
