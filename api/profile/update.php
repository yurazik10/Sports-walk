<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$input = readJsonBody();
$userId = (int)$authUser['id'];

$age = isset($input['age']) ? (int)$input['age'] : null;
$tnumber = isset($input['tnumber']) ? trim((string)$input['tnumber']) : null;
$name = isset($input['name']) ? trim((string)$input['name']) : null;
$city = isset($input['city']) ? trim((string)$input['city']) : null;
$avatarUrl = isset($input['avatar_url']) ? trim((string)$input['avatar_url']) : null;
$avatarBase64 = isset($input['avatar_base64']) ? trim((string)$input['avatar_base64']) : '';
if ($avatarBase64 !== '') {
    $storedAvatar = storeBase64Image($avatarBase64, 'avatar_' . $userId);
    if ($storedAvatar === null) {
        respondJson(array("success" => false, "error" => "Invalid avatar image"), 422);
    }
    $avatarUrl = $storedAvatar;
}

$profileUpdates = array();
$profileParams = array();
if ($age !== null) {
    $profileUpdates[] = "age = ?";
    $profileParams[] = $age;
}
if ($tnumber !== null && $tnumber !== '') {
    $profileUpdates[] = "tnumber = ?";
    $profileParams[] = $tnumber;
}
if (!empty($profileUpdates)) {
    $profileParams[] = $userId;
    $stmt = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $profileUpdates) . " WHERE id = ?");
    $stmt->execute($profileParams);
}

$userUpdates = array();
$userParams = array();
if ($name !== null && $name !== '') {
    $userUpdates[] = "name = ?";
    $userParams[] = $name;
}
if (columnExists($pdo, 'users', 'city') && $city !== null && $city !== '') {
    $userUpdates[] = "city = ?";
    $userParams[] = $city;
}
if ($avatarUrl !== null && $avatarUrl !== '') {
    $userUpdates[] = "avatar_url = ?";
    $userParams[] = $avatarUrl;
}
if (!empty($userUpdates)) {
    $userParams[] = $userId;
    $stmt = $pdo->prepare("UPDATE users SET " . implode(', ', $userUpdates) . " WHERE id = ?");
    $stmt->execute($userParams);
}

$hasCityColumn = columnExists($pdo, 'users', 'city');
$hasEmpathy = columnExists($pdo, 'user_profiles', 'empathy_points');
$hasReliability = columnExists($pdo, 'user_profiles', 'reliability_points');
$hasScore = columnExists($pdo, 'user_profiles', 'score_points');
$hasStreak = columnExists($pdo, 'user_profiles', 'streak_days');
$stmt = $pdo->prepare("
    SELECT
        u.id, u.email, u.name, " . ($hasCityColumn ? "u.city" : "NULL AS city") . ", u.avatar_url, u.provider,
        p.age, p.tnumber, p.rating, p.total_visited, p.total_entries,
        " . ($hasEmpathy ? "COALESCE(p.empathy_points, 0)" : "0") . " AS empathy_points,
        " . ($hasReliability ? "COALESCE(p.reliability_points, 100)" : "100") . " AS reliability_points,
        " . ($hasScore ? "COALESCE(p.score_points, 0)" : "0") . " AS score_points,
        " . ($hasStreak ? "COALESCE(p.streak_days, 0)" : "0") . " AS streak_days
    FROM users u
    LEFT JOIN user_profiles p ON u.id = p.id
    WHERE u.id = ?
");
$stmt->execute(array($userId));
$user = $stmt->fetch();

respondJson(array(
    "success" => true,
    "user" => $user
));
