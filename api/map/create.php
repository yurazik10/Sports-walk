<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();

$title = trim((string)($input['title'] ?? ''));
$address = trim((string)($input['address'] ?? ''));
$latitude = isset($input['latitude']) ? (float)$input['latitude'] : null;
$longitude = isset($input['longitude']) ? (float)$input['longitude'] : null;

if ($title === '' || $address === '' || $latitude === null || $longitude === null) {
    respondJson(array("success" => false, "error" => "title, address, latitude, longitude are required"), 422);
}

$photoUrl = trim((string)($input['photo_url'] ?? ''));
$photoBase64 = trim((string)($input['photo_base64'] ?? ''));
if ($photoBase64 !== '') {
    $storedPhoto = storeBase64Image($photoBase64, 'point');
    if ($storedPhoto === null) {
        respondJson(array("success" => false, "error" => "Invalid point photo"), 422);
    }
    $photoUrl = $storedPhoto;
}
$hasLighting = boolFlag($input['has_lighting'] ?? false);
$condition = normalizePointCondition((string)($input['point_condition'] ?? 'MEDIUM'));
$isQuiet = boolFlag($input['is_quiet_training'] ?? false);
$groundCategory = normalizeGroundCategory((string)($input['ground_category'] ?? 'WORKOUT'));
$noiseLevel = normalizeNoiseLevel((string)($input['noise_level'] ?? 'MEDIUM'));
$hasBench = boolFlag($input['has_bench'] ?? false);
$hasChangingRoom = boolFlag($input['has_changing_room'] ?? false);

$hasQuiet = columnExists($pdo, 'map_points', 'is_quiet_training');
$hasCategory = columnExists($pdo, 'map_points', 'ground_category');
$hasNoise = columnExists($pdo, 'map_points', 'noise_level');
$hasBenchCol = columnExists($pdo, 'map_points', 'has_bench');
$hasChangingCol = columnExists($pdo, 'map_points', 'has_changing_room');
$hasDiscomfort = columnExists($pdo, 'map_points', 'discomfort_votes');
$hasLegacyPaid = columnExists($pdo, 'map_points', 'is_paid');

$columns = array('title', 'address', 'latitude', 'longitude', 'photo_url', 'has_lighting', 'point_condition');
$values = array($title, $address, $latitude, $longitude, $photoUrl !== '' ? $photoUrl : null, $hasLighting, $condition);

if ($hasQuiet) {
    $columns[] = 'is_quiet_training';
    $values[] = $isQuiet;
} else if ($hasLegacyPaid) {
    $columns[] = 'is_paid';
    $values[] = 0;
}

if ($hasCategory) {
    $columns[] = 'ground_category';
    $values[] = $groundCategory;
}
if ($hasNoise) {
    $columns[] = 'noise_level';
    $values[] = $noiseLevel;
}
if ($hasBenchCol) {
    $columns[] = 'has_bench';
    $values[] = $hasBench;
}
if ($hasChangingCol) {
    $columns[] = 'has_changing_room';
    $values[] = $hasChangingRoom;
}
if ($hasDiscomfort) {
    $columns[] = 'discomfort_votes';
    $values[] = 0;
}

$columns[] = 'created_by';
$values[] = (int)$user['id'];

$placeholders = implode(', ', array_fill(0, count($columns), '?'));
$sql = "INSERT INTO map_points (" . implode(', ', $columns) . ") VALUES ($placeholders)";
$stmt = $pdo->prepare($sql);
$stmt->execute($values);

$pointId = (int)$pdo->lastInsertId();

$select = $pdo->prepare("
    SELECT
        mp.id,
        mp.title,
        mp.address,
        mp.latitude,
        mp.longitude,
        mp.photo_url,
        mp.has_lighting,
        mp.point_condition,
        " . ($hasQuiet ? "mp.is_quiet_training" : "0 AS is_quiet_training") . ",
        " . ($hasCategory ? "mp.ground_category" : "'WORKOUT' AS ground_category") . ",
        " . ($hasNoise ? "mp.noise_level" : "'MEDIUM' AS noise_level") . ",
        " . ($hasBenchCol ? "mp.has_bench" : "0 AS has_bench") . ",
        " . ($hasChangingCol ? "mp.has_changing_room" : "0 AS has_changing_room") . ",
        " . ($hasDiscomfort ? "mp.discomfort_votes" : "0 AS discomfort_votes") . ",
        mp.created_by,
        mp.created_at,
        0 AS trainings_count,
        0 AS total_duration_minutes
    FROM map_points mp
    WHERE mp.id = ?
");
$select->execute(array($pointId));
$point = $select->fetch();

respondJson(array(
    "success" => true,
    "point" => $point
));
