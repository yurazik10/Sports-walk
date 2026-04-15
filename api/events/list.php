<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
$status = normalizeEventStatus((string)($input['status'] ?? 'PLANNED'));
syncEventsLifecycle($pdo);

$hasActivity = columnExists($pdo, 'events', 'activity_type');
$hasNoise = columnExists($pdo, 'map_points', 'noise_level');
$hasBench = columnExists($pdo, 'map_points', 'has_bench');
$hasChanging = columnExists($pdo, 'map_points', 'has_changing_room');
$hasCategory = columnExists($pdo, 'map_points', 'ground_category');

$stmt = $pdo->prepare("
    SELECT
        e.id,
        e.creator_user_id,
        e.map_point_id,
        e.start_time,
        e.duration_minutes,
        e.max_participants,
        e.skill_level,
        e.is_quiet,
        e.status,
        " . ($hasActivity ? "e.activity_type" : "'WORKOUT' AS activity_type") . ",
        e.created_at,
        mp.title AS ground_title,
        mp.address AS ground_address,
        mp.has_lighting,
        " . ($hasNoise ? "mp.noise_level" : "'MEDIUM' AS noise_level") . ",
        " . ($hasBench ? "mp.has_bench" : "0 AS has_bench") . ",
        " . ($hasChanging ? "mp.has_changing_room" : "0 AS has_changing_room") . ",
        " . ($hasCategory ? "mp.ground_category" : "'WORKOUT' AS ground_category") . ",
        COUNT(DISTINCT ep.user_id) AS participants_count,
        COALESCE(GROUP_CONCAT(DISTINCT ep.user_id ORDER BY ep.user_id SEPARATOR ','), '') AS participant_ids
    FROM events e
    JOIN map_points mp ON mp.id = e.map_point_id
    LEFT JOIN event_participants ep ON ep.event_id = e.id
    WHERE e.status = ?
    GROUP BY e.id
    ORDER BY e.start_time ASC
");
$stmt->execute(array($status));
$events = $stmt->fetchAll();

respondJson(array(
    "success" => true,
    "user_id" => (int)$user['id'],
    "events" => $events
));
