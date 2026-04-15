<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
syncEventsLifecycle($pdo);

$limit = isset($input['limit']) ? max(1, min(100, (int)$input['limit'])) : 30;
$hasActivity = columnExists($pdo, 'events', 'activity_type');
$hasNoise = columnExists($pdo, 'map_points', 'noise_level');
$hasCategory = columnExists($pdo, 'map_points', 'ground_category');
$hasBench = columnExists($pdo, 'map_points', 'has_bench');
$hasChanging = columnExists($pdo, 'map_points', 'has_changing_room');
$hasDiscomfort = columnExists($pdo, 'map_points', 'discomfort_votes');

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
        DATE_ADD(e.start_time, INTERVAL e.duration_minutes MINUTE) AS end_time,
        DATE_ADD(DATE_ADD(e.start_time, INTERVAL e.duration_minutes MINUTE), INTERVAL 1 HOUR) AS review_deadline,
        mp.title AS ground_title,
        mp.address AS ground_address,
        mp.has_lighting,
        mp.point_condition,
        " . ($hasNoise ? "mp.noise_level" : "'MEDIUM' AS noise_level") . ",
        " . ($hasCategory ? "mp.ground_category" : "'WORKOUT' AS ground_category") . ",
        " . ($hasBench ? "mp.has_bench" : "0 AS has_bench") . ",
        " . ($hasChanging ? "mp.has_changing_room" : "0 AS has_changing_room") . ",
        " . ($hasDiscomfort ? "mp.discomfort_votes" : "0 AS discomfort_votes") . ",
        EXISTS(
            SELECT 1 FROM event_reviews er
            WHERE er.event_id = e.id AND er.user_id = ?
        ) AS has_review
    FROM events e
    JOIN event_participants me ON me.event_id = e.id AND me.user_id = ?
    JOIN map_points mp ON mp.id = e.map_point_id
    WHERE e.status = 'COMPLETED'
    ORDER BY e.start_time DESC
    LIMIT ?
");
$stmt->bindValue(1, (int)$user['id'], PDO::PARAM_INT);
$stmt->bindValue(2, (int)$user['id'], PDO::PARAM_INT);
$stmt->bindValue(3, $limit, PDO::PARAM_INT);
$stmt->execute();
$history = $stmt->fetchAll();

$participantsStmt = $pdo->prepare("
    SELECT ep.user_id, u.name
    FROM event_participants ep
    JOIN users u ON u.id = ep.user_id
    WHERE ep.event_id = ?
    ORDER BY u.name ASC
");

foreach ($history as &$item) {
    $participantsStmt->execute(array((int)$item['id']));
    $item['participants'] = $participantsStmt->fetchAll();
    $item['review_required'] = ((int)$item['has_review'] === 0);
    $item['review_allowed_until'] = $item['review_deadline'];
}
unset($item);

respondJson(array(
    "success" => true,
    "history" => $history
));
