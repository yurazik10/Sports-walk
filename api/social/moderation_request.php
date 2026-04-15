<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();

$reason = trim((string)($input['reason'] ?? 'Хочу помогать с модерацией'));
$threshold = 800;

$score = 0;
if (columnExists($pdo, 'user_profiles', 'score_points')) {
    $profileStmt = $pdo->prepare("SELECT COALESCE(score_points, 0) AS score_points FROM user_profiles WHERE id = ?");
    $profileStmt->execute(array((int)$user['id']));
    $score = (int)($profileStmt->fetch()['score_points'] ?? 0);
}

if ($score < $threshold) {
    respondJson(array(
        "success" => false,
        "error" => "Недостаточно рейтинга для заявки",
        "required_score" => $threshold,
        "current_score" => $score
    ), 422);
}

if (!tableExists($pdo, 'moderation_requests')) {
    respondJson(array("success" => false, "error" => "moderation_requests table is missing. Apply backend upgrade SQL first."), 500);
}

$stmt = $pdo->prepare("
    INSERT INTO moderation_requests (user_id, reason, status)
    VALUES (?, ?, 'PENDING')
");
$stmt->execute(array((int)$user['id'], $reason));

respondJson(array("success" => true));
