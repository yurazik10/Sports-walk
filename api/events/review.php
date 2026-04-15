<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();
syncEventsLifecycle($pdo);

$eventId = isset($input['event_id']) ? (int)$input['event_id'] : 0;
$mapPointId = isset($input['map_point_id']) ? (int)$input['map_point_id'] : 0;
$comment = trim((string)($input['comment'] ?? $input['text'] ?? ''));
$photoUrl = trim((string)($input['photo_url'] ?? ''));
$checkInLat = isset($input['check_in_lat']) ? (float)$input['check_in_lat'] : null;
$checkInLng = isset($input['check_in_lng']) ? (float)$input['check_in_lng'] : null;
$feltDiscomfort = boolFlag($input['felt_discomfort'] ?? false);
$lightingRating = isset($input['place_lighting_rating']) ? max(1, min(5, (int)$input['place_lighting_rating'])) : null;
$conditionRating = isset($input['place_condition_rating']) ? max(1, min(5, (int)$input['place_condition_rating'])) : null;
$noiseRating = isset($input['place_noise_rating']) ? max(1, min(5, (int)$input['place_noise_rating'])) : null;
$participantFeedback = $input['participant_feedback'] ?? array();
$praisedCount = max(0, (int)($input['praised_count'] ?? 0));
$helpedNewbie = boolFlag($input['helped_newbie'] ?? false);

if ($eventId <= 0) {
    respondJson(array("success" => false, "error" => "event_id is required"), 422);
}

if (!tableExists($pdo, 'event_reviews')) {
    respondJson(array("success" => false, "error" => "event_reviews table is missing. Apply backend upgrade SQL first."), 500);
}

if ($comment === '') {
    respondJson(array("success" => false, "error" => "Comment is required"), 422);
}

$hasPhotoOrCheckIn = ($photoUrl !== '') || ($checkInLat !== null && $checkInLng !== null);
if (!$hasPhotoOrCheckIn) {
    respondJson(array("success" => false, "error" => "Check-in or group photo is required"), 422);
}

$eventStmt = $pdo->prepare("
    SELECT e.id, e.map_point_id, e.start_time, e.duration_minutes, e.status
    FROM events e
    WHERE e.id = ?
    LIMIT 1
");
$eventStmt->execute(array($eventId));
$event = $eventStmt->fetch();
if (!$event) {
    respondJson(array("success" => false, "error" => "Event not found"), 404);
}
if ($event['status'] !== 'COMPLETED') {
    respondJson(array("success" => false, "error" => "Review can be sent only for completed events"), 422);
}

$mapPointId = $mapPointId > 0 ? $mapPointId : (int)$event['map_point_id'];
if ($mapPointId <= 0) {
    respondJson(array("success" => false, "error" => "map_point_id is required"), 422);
}

$participantStmt = $pdo->prepare("SELECT 1 FROM event_participants WHERE event_id = ? AND user_id = ? LIMIT 1");
$participantStmt->execute(array($eventId, (int)$user['id']));
if (!$participantStmt->fetch()) {
    respondJson(array("success" => false, "error" => "Only participants can leave a review"), 403);
}

$startTime = date_create((string)$event['start_time']);
if (!$startTime) {
    respondJson(array("success" => false, "error" => "Invalid event dates"), 422);
}
$eventEnd = clone $startTime;
$eventEnd->modify('+' . ((int)$event['duration_minutes']) . ' minutes');
$deadline = clone $eventEnd;
$deadline->modify('+1 hour');
if (new DateTime() > $deadline) {
    respondJson(array("success" => false, "error" => "Review window is closed"), 422);
}

$alreadyStmt = $pdo->prepare("SELECT 1 FROM event_reviews WHERE event_id = ? AND user_id = ? LIMIT 1");
$alreadyStmt->execute(array($eventId, (int)$user['id']));
if ($alreadyStmt->fetch()) {
    respondJson(array("success" => false, "error" => "Review already submitted"), 409);
}

$participantFeedbackJson = null;
if (is_array($participantFeedback)) {
    $participantFeedbackJson = json_encode($participantFeedback, JSON_UNESCAPED_UNICODE);
} elseif (is_string($participantFeedback) && trim($participantFeedback) !== '') {
    $participantFeedbackJson = trim($participantFeedback);
}

$hasCheckInLat = columnExists($pdo, 'event_reviews', 'checkin_lat');
$hasCheckInLng = columnExists($pdo, 'event_reviews', 'checkin_lng');
$hasLightingRating = columnExists($pdo, 'event_reviews', 'place_lighting_rating');
$hasConditionRating = columnExists($pdo, 'event_reviews', 'place_condition_rating');
$hasNoiseRating = columnExists($pdo, 'event_reviews', 'place_noise_rating');
$hasParticipantFeedback = columnExists($pdo, 'event_reviews', 'participants_feedback_json');

$columns = array('event_id', 'map_point_id', 'user_id', 'review_text', 'photo_url', 'felt_discomfort');
$values = array(
    $eventId,
    $mapPointId,
    (int)$user['id'],
    $comment,
    $photoUrl !== '' ? $photoUrl : null,
    $feltDiscomfort
);

if ($hasCheckInLat) {
    $columns[] = 'checkin_lat';
    $values[] = $checkInLat;
}
if ($hasCheckInLng) {
    $columns[] = 'checkin_lng';
    $values[] = $checkInLng;
}
if ($hasLightingRating) {
    $columns[] = 'place_lighting_rating';
    $values[] = $lightingRating;
}
if ($hasConditionRating) {
    $columns[] = 'place_condition_rating';
    $values[] = $conditionRating;
}
if ($hasNoiseRating) {
    $columns[] = 'place_noise_rating';
    $values[] = $noiseRating;
}
if ($hasParticipantFeedback) {
    $columns[] = 'participants_feedback_json';
    $values[] = $participantFeedbackJson;
}

$placeholders = implode(', ', array_fill(0, count($columns), '?'));
$insertSql = "INSERT INTO event_reviews (" . implode(', ', $columns) . ") VALUES ($placeholders)";

$pdo->beginTransaction();
try {
    $ins = $pdo->prepare($insertSql);
    $ins->execute($values);

    if ($feltDiscomfort === 1 && tableExists($pdo, 'awkward_zone_votes')) {
        $vote = $pdo->prepare("
            INSERT INTO awkward_zone_votes (map_point_id, user_id, is_discomfort)
            VALUES (?, ?, 1)
            ON DUPLICATE KEY UPDATE
                is_discomfort = VALUES(is_discomfort),
                created_at = CURRENT_TIMESTAMP
        ");
        $vote->execute(array($mapPointId, (int)$user['id']));
    }

    $helpfulCount = 0;
    if (is_array($participantFeedback)) {
        foreach ($participantFeedback as $item) {
            if (!is_array($item)) continue;
            if (!empty($item['helpful'])) $helpfulCount++;
        }
    }
    $scoreDelta = $praisedCount + $helpfulCount + ($helpedNewbie ? 3 : 0);
    if ($scoreDelta > 0 && tableExists($pdo, 'user_profiles')) {
        $setParts = array();
        if (columnExists($pdo, 'user_profiles', 'empathy_points')) {
            $setParts[] = "empathy_points = empathy_points + " . (int)$scoreDelta;
        }
        if (columnExists($pdo, 'user_profiles', 'score_points')) {
            $setParts[] = "score_points = score_points + " . (int)$scoreDelta;
        }
        if (!empty($setParts)) {
            $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
            $up->execute(array((int)$user['id']));
        }
    }

    if (tableExists($pdo, 'awkward_zone_votes') && columnExists($pdo, 'map_points', 'discomfort_votes')) {
        $updDiscomfort = $pdo->prepare("
            UPDATE map_points mp
            SET mp.discomfort_votes = (
                SELECT COUNT(*) FROM awkward_zone_votes v
                WHERE v.map_point_id = mp.id AND v.is_discomfort = 1
            )
            WHERE mp.id = ?
        ");
        $updDiscomfort->execute(array($mapPointId));
    }

    $pdo->commit();
} catch (Exception $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    respondJson(array("success" => false, "error" => "Failed to save review"), 500);
}

respondJson(array(
    "success" => true,
    "review_deadline" => $deadline->format('Y-m-d H:i:s')
));

