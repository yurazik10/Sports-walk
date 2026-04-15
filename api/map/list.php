<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
$city = trim((string)($input['city'] ?? ''));

$hasQuiet = columnExists($pdo, 'map_points', 'is_quiet_training');
$hasCategory = columnExists($pdo, 'map_points', 'ground_category');
$hasNoise = columnExists($pdo, 'map_points', 'noise_level');
$hasBench = columnExists($pdo, 'map_points', 'has_bench');
$hasChanging = columnExists($pdo, 'map_points', 'has_changing_room');
$hasDiscomfort = columnExists($pdo, 'map_points', 'discomfort_votes');

$sql = "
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
        " . ($hasBench ? "mp.has_bench" : "0 AS has_bench") . ",
        " . ($hasChanging ? "mp.has_changing_room" : "0 AS has_changing_room") . ",
        " . ($hasDiscomfort ? "mp.discomfort_votes" : "0 AS discomfort_votes") . ",
        mp.created_by,
        mp.created_at,
        COALESCE(SUM(CASE WHEN e.status = 'PLANNED' THEN 1 ELSE 0 END), 0) AS trainings_count,
        COALESCE(SUM(CASE WHEN e.status = 'PLANNED' THEN e.duration_minutes ELSE 0 END), 0) AS total_duration_minutes
    FROM map_points mp
    LEFT JOIN events e ON e.map_point_id = mp.id
";

$params = array();
if ($city !== '') {
    $sql .= " WHERE mp.address LIKE ? ";
    $params[] = '%' . $city . '%';
}
$sql .= " GROUP BY mp.id ORDER BY mp.created_at DESC ";

$stmt = $pdo->prepare($sql);
$stmt->execute($params);
$points = $stmt->fetchAll();

respondJson(array(
    "success" => true,
    "user_id" => (int)$user['id'],
    "points" => $points
));

