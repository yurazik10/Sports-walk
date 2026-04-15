<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$input = readJsonBody();

$email = isset($input['email']) ? filter_var($input['email'], FILTER_VALIDATE_EMAIL) : '';
$password = isset($input['password']) ? $input['password'] : '';

if (!$email || !$password) {
    echo json_encode(array("success" => false, "error" => "Email and password required"));
    exit;
}

$pdo = getConnection();
$hasCityColumn = columnExists($pdo, 'users', 'city');

$stmt = $pdo->prepare("
    SELECT u.id, u.email, u.password_hash, u.name, " . ($hasCityColumn ? "u.city" : "NULL AS city") . ", u.avatar_url, u.provider,
           p.age, p.tnumber, p.rating, p.total_visited, p.total_entries
    FROM users u
    LEFT JOIN user_profiles p ON u.id = p.id
    WHERE u.email = ? AND u.provider = 'email'
");
$stmt->execute(array($email));
$user = $stmt->fetch();

if (!$user || !password_verify($password, $user['password_hash'])) {
    echo json_encode(array("success" => false, "error" => "Invalid email or password"));
    exit;
}

$token = bin2hex(random_bytes(32));
$expiresAt = date('Y-m-d H:i:s', strtotime('+30 days'));

$stmt = $pdo->prepare("INSERT INTO user_tokens (user_id, token, expires_at) VALUES (?, ?, ?)");
$stmt->execute(array($user['id'], $token, $expiresAt));

unset($user['password_hash']);

echo json_encode(array(
    "success" => true,
    "token" => $token,
    "user" => $user
));
?>
