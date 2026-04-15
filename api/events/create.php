<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
syncEventsLifecycle($pdo);

$mapPointId = isset($input['map_point_id']) ? (int)$input['map_point_id'] : 0;
$startTime = trim((string)($input['start_time'] ?? ''));
$durationMinutes = isset($input['duration_minutes']) ? (int)$input['duration_minutes'] : 0;
$maxParticipants = isset($input['max_participants']) ? (int)$input['max_participants'] : 0;
$skillLevel = normalizeSkillLevel((string)($input['skill_level'] ?? 'BEGINNER'));
$isQuiet = boolFlag($input['is_quiet'] ?? false);
$activityType = normalizeGroundCategory((string)($input['activity_type'] ?? 'WORKOUT'));

if ($mapPointId <= 0 || $startTime === '' || $durationMinutes <= 0 || $maxParticipants < 2) {
    respondJson(array("success" => false, "error" => "Invalid payload"), 422);
}

$parsedStart = date_create($startTime);
if (!$parsedStart) {
    respondJson(array("success" => false, "error" => "Invalid start_time format"), 422);
}
if ($parsedStart < new DateTime()) {
    respondJson(array("success" => false, "error" => "Event cannot be created in the past"), 422);
}

$exists = $pdo->prepare("SELECT id FROM map_points WHERE id = ?");
$exists->execute(array($mapPointId));
if (!$exists->fetch()) {
    respondJson(array("success" => false, "error" => "Map point not found"), 404);
}

$hasActivity = columnExists($pdo, 'events', 'activity_type');
$hasNoise = columnExists($pdo, 'map_points', 'noise_level');
$hasBench = columnExists($pdo, 'map_points', 'has_bench');
$hasChanging = columnExists($pdo, 'map_points', 'has_changing_room');
$hasCategory = columnExists($pdo, 'map_points', 'ground_category');

$pdo->beginTransaction();
try {
    if ($hasActivity) {
        $ins = $pdo->prepare("
            INSERT INTO events (
                creator_user_id, map_point_id, start_time, duration_minutes,
                max_participants, skill_level, is_quiet, status, activity_type
            ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PLANNED', ?)
        ");
        $ins->execute(array(
            (int)$user['id'],
            $mapPointId,
            $parsedStart->format('Y-m-d H:i:s'),
            $durationMinutes,
            $maxParticipants,
            $skillLevel,
            $isQuiet,
            $activityType
        ));
    } else {
        $ins = $pdo->prepare("
            INSERT INTO events (
                creator_user_id, map_point_id, start_time, duration_minutes,
                max_participants, skill_level, is_quiet, status
            ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PLANNED')
        ");
        $ins->execute(array(
            (int)$user['id'],
            $mapPointId,
            $parsedStart->format('Y-m-d H:i:s'),
            $durationMinutes,
            $maxParticipants,
            $skillLevel,
            $isQuiet
        ));
    }
    $eventId = (int)$pdo->lastInsertId();

    $join = $pdo->prepare("INSERT INTO event_participants (event_id, user_id) VALUES (?, ?)");
    $join->execute(array($eventId, (int)$user['id']));

    if (tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'total_entries')) {
        $setParts = array("total_entries = total_entries + 1");
        if (columnExists($pdo, 'user_profiles', 'score_points')) {
            $setParts[] = "score_points = score_points + 1";
        }
        $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
        $up->execute(array((int)$user['id']));
    }

    $pdo->commit();
} catch (Exception $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    respondJson(array("success" => false, "error" => "Failed to create event"), 500);
}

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
    WHERE e.id = ?
    GROUP BY e.id
");
$stmt->execute(array($eventId));
$event = $stmt->fetch();

respondJson(array(
    "success" => true,
    "event" => $event
));
