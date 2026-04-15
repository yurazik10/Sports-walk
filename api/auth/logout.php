<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$token = getBearerToken();
if ($token !== '') {
    $pdo = getConnection();
    
    $stmt = $pdo->prepare("DELETE FROM user_tokens WHERE token = ?");
    $stmt->execute(array($token));
}

echo json_encode(array("success" => true, "message" => "Logged out"));
?>
