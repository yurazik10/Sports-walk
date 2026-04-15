<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
$scope = strtolower(trim((string)($input['scope'] ?? 'country'))); // district|city|country
$hasCity = columnExists($pdo, 'users', 'city');
$hasScore = columnExists($pdo, 'user_profiles', 'score_points');
$hasEmpathy = columnExists($pdo, 'user_profiles', 'empathy_points');
$hasReliability = columnExists($pdo, 'user_profiles', 'reliability_points');

$base = "
    SELECT
        u.id,
        u.name,
        " . ($hasCity ? "u.city" : "NULL AS city") . ",
        " . ($hasScore ? "COALESCE(p.score_points, 0)" : "0") . " AS score_points,
        " . ($hasEmpathy ? "COALESCE(p.empathy_points, 0)" : "0") . " AS empathy_points,
        " . ($hasReliability ? "COALESCE(p.reliability_points, 0)" : "0") . " AS reliability_points
    FROM users u
    LEFT JOIN user_profiles p ON p.id = u.id
";

$params = array();
if ($scope === 'city') {
    if ($hasCity) {
        $cityStmt = $pdo->prepare("SELECT city FROM users WHERE id = ?");
        $cityStmt->execute(array((int)$user['id']));
        $city = (string)($cityStmt->fetch()['city'] ?? '');
        if ($city !== '') {
            $base .= " WHERE u.city = ? ";
            $params[] = $city;
        }
    }
}

$base .= " ORDER BY score_points DESC, empathy_points DESC LIMIT 100 ";
$stmt = $pdo->prepare($base);
$stmt->execute($params);
$rows = $stmt->fetchAll();

$ranked = array();
$rank = 1;
foreach ($rows as $row) {
    $league = 'Бронзовая';
    $score = (int)$row['score_points'];
    if ($score >= 3000) $league = 'Алмазная';
    else if ($score >= 2000) $league = 'Золотая';
    else if ($score >= 1000) $league = 'Серебряная';
    $row['rank'] = $rank++;
    $row['league'] = $league;
    $ranked[] = $row;
}

respondJson(array(
    "success" => true,
    "scope" => $scope,
    "leaders" => $ranked
));
