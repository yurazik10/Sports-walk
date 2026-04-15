<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$user = requireAuthUser($pdo);
$input = readJsonBody();

$mapPointId = isset($input['map_point_id']) ? (int)$input['map_point_id'] : 0;
$isDiscomfort = boolFlag($input['is_discomfort'] ?? true);

if ($mapPointId <= 0) {
    respondJson(array("success" => false, "error" => "map_point_id is required"), 422);
}
if (!tableExists($pdo, 'awkward_zone_votes') || !columnExists($pdo, 'map_points', 'discomfort_votes')) {
    respondJson(array("success" => false, "error" => "Discomfort voting is not configured yet. Apply backend upgrade SQL first."), 500);
}

$pdo->beginTransaction();
try {
    $ins = $pdo->prepare("
        INSERT INTO awkward_zone_votes (map_point_id, user_id, is_discomfort)
        VALUES (?, ?, ?)
        ON DUPLICATE KEY UPDATE
            is_discomfort = VALUES(is_discomfort),
            created_at = CURRENT_TIMESTAMP
    ");
    $ins->execute(array($mapPointId, (int)$user['id'], $isDiscomfort));

    $upd = $pdo->prepare("
        UPDATE map_points mp
        SET mp.discomfort_votes = (
            SELECT COUNT(*) FROM awkward_zone_votes v
            WHERE v.map_point_id = mp.id AND v.is_discomfort = 1
        )
        WHERE mp.id = ?
    ");
    $upd->execute(array($mapPointId));

    $pdo->commit();
} catch (Exception $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    respondJson(array("success" => false, "error" => "Failed to save vote"), 500);
}

respondJson(array("success" => true));
