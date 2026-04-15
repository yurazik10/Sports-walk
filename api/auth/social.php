<?php
error_reporting(0);
ini_set('display_errors', 0);

require_once __DIR__ . '/../config/common.php';
require_once __DIR__ . '/../config/oauth.php';
requirePostAndCors();

function httpPostForm(string $url, array $form): array {
    if (function_exists('curl_init')) {
        $ch = curl_init($url);
        curl_setopt($ch, CURLOPT_POST, true);
        curl_setopt($ch, CURLOPT_POSTFIELDS, http_build_query($form));
        curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
        curl_setopt($ch, CURLOPT_CONNECTTIMEOUT, 15);
        curl_setopt($ch, CURLOPT_TIMEOUT, 30);
        curl_setopt($ch, CURLOPT_HTTPHEADER, array(
            'Content-Type: application/x-www-form-urlencoded',
            'Accept: application/json',
            'User-Agent: TrainTogetherOAuth/1.0'
        ));
        $raw = curl_exec($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $curlErr = curl_error($ch);
        curl_close($ch);
        if ($raw === false) {
            throw new Exception('OAuth token request failed: ' . ($curlErr !== '' ? $curlErr : 'unknown cURL error'));
        }
        if (!is_string($raw) || $raw === '') {
            throw new Exception('OAuth token response is empty (http code ' . $code . ')');
        }
        $json = json_decode($raw, true);
        if (!is_array($json)) {
            throw new Exception('Invalid OAuth token response (http code ' . $code . ')');
        }
        if ($code >= 400) {
            throw new Exception(
                'OAuth token request failed (http ' . $code . '): ' .
                ($json['error_description'] ?? $json['error'] ?? 'unknown error')
            );
        }
        return $json;
    }

    $context = stream_context_create(array(
        'http' => array(
            'method' => 'POST',
            'header' => "Content-type: application/x-www-form-urlencoded\r\n",
            'content' => http_build_query($form)
        )
    ));
    $raw = @file_get_contents($url, false, $context);
    if (!is_string($raw) || $raw === '') {
        $lastError = error_get_last();
        $details = is_array($lastError) ? ($lastError['message'] ?? '') : '';
        throw new Exception('OAuth token response is empty' . ($details !== '' ? (': ' . $details) : ''));
    }
    $json = json_decode($raw, true);
    if (!is_array($json)) {
        throw new Exception('Invalid OAuth token response');
    }
    return $json;
}

function httpGetJson(string $url, array $headers): array {
    if (function_exists('curl_init')) {
        $ch = curl_init($url);
        curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
        curl_setopt($ch, CURLOPT_CONNECTTIMEOUT, 15);
        curl_setopt($ch, CURLOPT_TIMEOUT, 30);
        curl_setopt($ch, CURLOPT_HTTPHEADER, $headers);
        $raw = curl_exec($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $curlErr = curl_error($ch);
        curl_close($ch);
        if ($raw === false) {
            throw new Exception('OAuth user request failed: ' . ($curlErr !== '' ? $curlErr : 'unknown cURL error'));
        }
        if (!is_string($raw) || $raw === '') {
            throw new Exception('OAuth user response is empty (http code ' . $code . ')');
        }
        $json = json_decode($raw, true);
        if (!is_array($json)) {
            throw new Exception('Invalid OAuth user response (http code ' . $code . ')');
        }
        if ($code >= 400) {
            throw new Exception(
                'OAuth user request failed (http ' . $code . '): ' .
                ($json['error_description'] ?? $json['error'] ?? 'unknown error')
            );
        }
        return $json;
    }

    $context = stream_context_create(array(
        'http' => array(
            'method' => 'GET',
            'header' => implode("\r\n", $headers)
        )
    ));
    $raw = @file_get_contents($url, false, $context);
    if (!is_string($raw) || $raw === '') {
        $lastError = error_get_last();
        $details = is_array($lastError) ? ($lastError['message'] ?? '') : '';
        throw new Exception('OAuth user response is empty' . ($details !== '' ? (': ' . $details) : ''));
    }
    $json = json_decode($raw, true);
    if (!is_array($json)) {
        throw new Exception('Invalid OAuth user response');
    }
    return $json;
}

$input = readJsonBody();
$provider = strtolower(trim((string)($input['provider'] ?? '')));
$code = trim((string)($input['code'] ?? ''));
$redirectUri = trim((string)($input['redirect_uri'] ?? ''));
$providerDbValue = 'YANDEX';

if ($provider !== 'yandex') {
    respondJson(array('success' => false, 'error' => 'Only yandex provider is supported'), 422);
}
if ($code === '') {
    respondJson(array('success' => false, 'error' => 'Provider and code are required'), 422);
}

$yandexClientId = getenv('YANDEX_CLIENT_ID') ?: (defined('YANDEX_CLIENT_ID') ? YANDEX_CLIENT_ID : '');
$yandexClientSecret = getenv('YANDEX_CLIENT_SECRET') ?: (defined('YANDEX_CLIENT_SECRET') ? YANDEX_CLIENT_SECRET : '');
$expectedRedirectUri = getenv('YANDEX_REDIRECT_URI') ?: (defined('YANDEX_REDIRECT_URI') ? YANDEX_REDIRECT_URI : '');
if ($yandexClientId === 'YOUR_YANDEX_CLIENT_ID' || $yandexClientSecret === 'YOUR_YANDEX_CLIENT_SECRET') {
    respondJson(array('success' => false, 'error' => 'Set YANDEX_CLIENT_ID and YANDEX_CLIENT_SECRET on backend'), 500);
}
if (trim($yandexClientId) === '' || trim($yandexClientSecret) === '') {
    respondJson(array('success' => false, 'error' => 'Set YANDEX_CLIENT_ID and YANDEX_CLIENT_SECRET on backend'), 500);
}
if (trim($redirectUri) === '' && trim($expectedRedirectUri) !== '') {
    $redirectUri = trim($expectedRedirectUri);
}
$normalizeUri = function (string $value): string {
    return rtrim(trim($value), '/');
};
if (trim($expectedRedirectUri) !== '' && $normalizeUri($redirectUri) !== $normalizeUri($expectedRedirectUri)) {
    respondJson(array(
        'success' => false,
        'error' => 'Invalid redirect_uri',
        'expected_redirect_uri' => $expectedRedirectUri
    ), 422);
}

$pdo = getConnection();

try {
    $tokenData = httpPostForm('https://oauth.yandex.ru/token', array(
        'grant_type' => 'authorization_code',
        'client_id' => $yandexClientId,
        'client_secret' => $yandexClientSecret,
        'code' => $code,
        'redirect_uri' => $redirectUri
    ));

    $accessToken = trim((string)($tokenData['access_token'] ?? ''));
    if ($accessToken === '') {
        throw new Exception('Failed to obtain Yandex access token');
    }

    $userInfo = httpGetJson(
        'https://login.yandex.ru/info?format=json',
        array(
            'Authorization: OAuth ' . $accessToken,
            'Accept: application/json'
        )
    );

    $socialId = trim((string)($userInfo['id'] ?? ''));
    if ($socialId === '') {
        throw new Exception('Yandex user id is missing');
    }

    $email = trim((string)($userInfo['default_email'] ?? ''));
    if ($email === '') {
        $email = 'yandex_' . $socialId . '@oauth.local';
    }

    $name = trim((string)($userInfo['real_name'] ?? $userInfo['display_name'] ?? $userInfo['login'] ?? ''));
    if ($name === '') {
        $name = 'Пользователь Яндекс';
    }

    $avatarId = trim((string)($userInfo['default_avatar_id'] ?? ''));
    $avatarUrl = $avatarId !== '' ? ('https://avatars.yandex.net/get-yapic/' . $avatarId . '/islands-200') : null;

    $hasYandexId = columnExists($pdo, 'users', 'yandex_id');
    $hasProvider = columnExists($pdo, 'users', 'provider');
    $hasEmail = columnExists($pdo, 'users', 'email');
    $hasName = columnExists($pdo, 'users', 'name');
    $hasAvatar = columnExists($pdo, 'users', 'avatar_url');
    $hasPasswordHash = columnExists($pdo, 'users', 'password_hash');
    $hasLastLogin = columnExists($pdo, 'users', 'last_login');

    $pdo->beginTransaction();

    $existing = null;
    if ($hasYandexId) {
        $stmt = $pdo->prepare('SELECT id FROM users WHERE yandex_id = ? OR email = ? LIMIT 1');
        $stmt->execute(array($socialId, $email));
        $existing = $stmt->fetch();
    } else if ($hasEmail) {
        $stmt = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
        $stmt->execute(array($email));
        $existing = $stmt->fetch();
    }

    if ($existing) {
        $userId = (int)$existing['id'];

        $setParts = array();
        $params = array();

        if ($hasYandexId) {
            $setParts[] = 'yandex_id = ?';
            $params[] = $socialId;
        }
        if ($hasProvider) {
            $setParts[] = 'provider = ?';
            $params[] = $providerDbValue;
        }
        if ($hasEmail) {
            $setParts[] = 'email = ?';
            $params[] = $email;
        }
        if ($hasName) {
            $setParts[] = 'name = ?';
            $params[] = $name;
        }
        if ($hasAvatar && $avatarUrl !== null) {
            $setParts[] = 'avatar_url = ?';
            $params[] = $avatarUrl;
        }
        if ($hasLastLogin) {
            $setParts[] = 'last_login = NOW()';
        }

        if (!empty($setParts)) {
            $params[] = $userId;
            $stmt = $pdo->prepare('UPDATE users SET ' . implode(', ', $setParts) . ' WHERE id = ?');
            $stmt->execute($params);
        }
    } else {
        $columns = array();
        $holders = array();
        $params = array();

        if ($hasYandexId) {
            $columns[] = 'yandex_id';
            $holders[] = '?';
            $params[] = $socialId;
        }
        if ($hasEmail) {
            $columns[] = 'email';
            $holders[] = '?';
            $params[] = $email;
        }
        if ($hasPasswordHash) {
            $columns[] = 'password_hash';
            $holders[] = '?';
            $params[] = password_hash(bin2hex(random_bytes(16)), PASSWORD_DEFAULT);
        }
        if ($hasName) {
            $columns[] = 'name';
            $holders[] = '?';
            $params[] = $name;
        }
        if ($hasAvatar) {
            $columns[] = 'avatar_url';
            $holders[] = '?';
            $params[] = $avatarUrl;
        }
        if ($hasProvider) {
            $columns[] = 'provider';
            $holders[] = '?';
            $params[] = $providerDbValue;
        }
        if ($hasLastLogin) {
            $columns[] = 'last_login';
            $holders[] = 'NOW()';
        }

        if (empty($columns)) {
            throw new Exception('Users table is missing required columns for social login');
        }

        $stmt = $pdo->prepare('INSERT INTO users (' . implode(', ', $columns) . ') VALUES (' . implode(', ', $holders) . ')');
        $stmt->execute($params);
        $userId = (int)$pdo->lastInsertId();
    }

    if (tableExists($pdo, 'user_profiles')) {
        $checkProfile = $pdo->prepare('SELECT id FROM user_profiles WHERE id = ? LIMIT 1');
        $checkProfile->execute(array($userId));
        if (!$checkProfile->fetch()) {
            $insProfile = $pdo->prepare('INSERT INTO user_profiles (id) VALUES (?)');
            $insProfile->execute(array($userId));
        }
    }

    $token = bin2hex(random_bytes(32));
    $expiresAt = date('Y-m-d H:i:s', strtotime('+30 days'));
    $stmt = $pdo->prepare('INSERT INTO user_tokens (user_id, token, expires_at) VALUES (?, ?, ?)');
    $stmt->execute(array($userId, $token, $expiresAt));

    $hasCity = columnExists($pdo, 'users', 'city');
    $hasEmpathy = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'empathy_points');
    $hasReliability = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'reliability_points');
    $hasScore = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'score_points');
    $hasStreak = tableExists($pdo, 'user_profiles') && columnExists($pdo, 'user_profiles', 'streak_days');

    $stmt = $pdo->prepare(" 
        SELECT
            u.id,
            u.email,
            u.name,
            " . ($hasCity ? "u.city" : "NULL AS city") . ",
            u.avatar_url,
            u.provider,
            p.age,
            p.tnumber,
            p.rating,
            p.total_visited,
            p.total_entries,
            " . ($hasEmpathy ? "COALESCE(p.empathy_points, 0)" : "0") . " AS empathy_points,
            " . ($hasReliability ? "COALESCE(p.reliability_points, 100)" : "100") . " AS reliability_points,
            " . ($hasScore ? "COALESCE(p.score_points, 0)" : "0") . " AS score_points,
            " . ($hasStreak ? "COALESCE(p.streak_days, 0)" : "0") . " AS streak_days
        FROM users u
        LEFT JOIN user_profiles p ON u.id = p.id
        WHERE u.id = ?
        LIMIT 1
    ");
    $stmt->execute(array($userId));
    $user = $stmt->fetch();

    $pdo->commit();

    respondJson(array(
        'success' => true,
        'token' => $token,
        'user' => $user
    ));
} catch (Exception $e) {
    if ($pdo->inTransaction()) {
        $pdo->rollBack();
    }
    respondJson(array('success' => false, 'error' => $e->getMessage()), 401);
}
