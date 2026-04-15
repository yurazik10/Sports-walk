<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$pdo = getConnection();
$authUser = requireAuthUser($pdo);
$userId = (int)$authUser['id'];

$set = array("total_entries = total_entries + 1");
if (columnExists($pdo, 'user_profiles', 'reliability_points')) {
    $set[] = "reliability_points = reliability_points + 1";
}
if (columnExists($pdo, 'user_profiles', 'score_points')) {
    $set[] = "score_points = score_points + 2";
}
$stmt = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $set) . " WHERE id = ?");
$stmt->execute(array($userId));

respondJson(array("success" => true, "message" => "Entry counted"));
