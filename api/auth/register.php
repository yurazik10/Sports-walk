<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
requirePostAndCors();

$input = readJsonBody();

$email = isset($input['email']) ? filter_var($input['email'], FILTER_VALIDATE_EMAIL) : '';
$password = isset($input['password']) ? $input['password'] : '';
$name = isset($input['name']) ? trim($input['name']) : '';
$city = isset($input['city']) ? trim((string)$input['city']) : '';

if (!$email) {
    echo json_encode(array("success" => false, "error" => "Invalid email"));
    exit;
}

if (strlen($password) < 6) {
    echo json_encode(array("success" => false, "error" => "Password must be at least 6 characters"));
    exit;
}

$pdo = getConnection();

// Проверка email
$stmt = $pdo->prepare("SELECT id FROM users WHERE email = ?");
$stmt->execute(array($email));
if ($stmt->fetch()) {
    echo json_encode(array("success" => false, "error" => "Email already registered"));
    exit;
}

$passwordHash = password_hash($password, PASSWORD_DEFAULT);
$pdo->beginTransaction();

try {
    $displayName = $name ? $name : explode('@', $email)[0];
    
    $hasCityColumn = columnExists($pdo, 'users', 'city');
    if ($hasCityColumn) {
        $stmt = $pdo->prepare("INSERT INTO users (email, password_hash, name, city, provider) VALUES (?, ?, ?, ?, 'email')");
        $stmt->execute(array($email, $passwordHash, $displayName, $city !== '' ? $city : null));
    } else {
        $stmt = $pdo->prepare("INSERT INTO users (email, password_hash, name, provider) VALUES (?, ?, ?, 'email')");
        $stmt->execute(array($email, $passwordHash, $displayName));
    }
    $userId = $pdo->lastInsertId();

    $stmt = $pdo->prepare("INSERT INTO user_profiles (id) VALUES (?)");
    $stmt->execute(array($userId));

    $token = bin2hex(random_bytes(32));
    $expiresAt = date('Y-m-d H:i:s', strtotime('+30 days'));

    $stmt = $pdo->prepare("INSERT INTO user_tokens (user_id, token, expires_at) VALUES (?, ?, ?)");
    $stmt->execute(array($userId, $token, $expiresAt));

    $pdo->commit();

    $stmt = $pdo->prepare("
        SELECT u.id, u.email, u.name, " . (columnExists($pdo, 'users', 'city') ? "u.city" : "NULL AS city") . ", u.avatar_url, u.provider,
               p.age, p.tnumber, p.rating, p.total_visited, p.total_entries
        FROM users u
        LEFT JOIN user_profiles p ON u.id = p.id
        WHERE u.id = ?
    ");
    $stmt->execute(array($userId));
    $user = $stmt->fetch();

    echo json_encode(array(
        "success" => true,
        "token" => $token,
        "user" => $user
    ));

} catch (Exception $e) {
    $pdo->rollBack();
    echo json_encode(array("success" => false, "error" => "Registration failed"));
}
?>
