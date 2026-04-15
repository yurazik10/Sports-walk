<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
syncEventsLifecycle($pdo);
$hasCityColumn = columnExists($pdo, 'users', 'city');
$hasEmpathy = columnExists($pdo, 'user_profiles', 'empathy_points');
$hasReliability = columnExists($pdo, 'user_profiles', 'reliability_points');
$hasScore = columnExists($pdo, 'user_profiles', 'score_points');
$hasStreak = columnExists($pdo, 'user_profiles', 'streak_days');

$stmt = $pdo->prepare("
    SELECT
        u.id,
        u.email,
        u.name,
        " . ($hasCityColumn ? "u.city" : "NULL AS city") . ",
        u.avatar_url,
        u.provider,
        p.age,
        p.tnumber,
        p.rating,
        p.total_visited,
        p.total_entries,
        " . ($hasEmpathy ? "COALESCE(p.empathy_points, 0)" : "0") . " AS empathy_points,
        " . ($hasReliability ? "COALESCE(p.reliability_points, 100)" : "100") . " AS reliability_points,
        " . ($hasScore ? "COALESCE(p.score_points, 0)" : "0") . " AS score_points,
        " . ($hasStreak ? "COALESCE(p.streak_days, 0)" : "0") . " AS streak_days
    FROM users u
    LEFT JOIN user_profiles p ON u.id = p.id
    WHERE u.id = ?
    LIMIT 1
");
$stmt->execute(array((int)$authUser['id']));
$user = $stmt->fetch();

if (!$user) {
    respondJson(array("success" => false, "error" => "User not found"), 404);
}

respondJson(array(
    "success" => true,
    "user" => $user
));
