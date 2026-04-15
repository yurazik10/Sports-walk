<?php
require_once __DIR__ . '/database.php';

function readJsonBody(): array {
    $raw = file_get_contents('php://input');
    if (!$raw) return $_POST ?: array();
    $decoded = json_decode($raw, true);
    return is_array($decoded) ? $decoded : ($_POST ?: array());
}

function getAuthHeaderValue(): string {
    $headers = function_exists('getallheaders') ? getallheaders() : array();
    if (isset($headers['Authorization'])) return trim($headers['Authorization']);
    if (isset($headers['authorization'])) return trim($headers['authorization']);
    return '';
}

function getBearerToken(): string {
    $authHeader = getAuthHeaderValue();
    if (!$authHeader) return '';
    if (preg_match('/Bearer\s+(.+)$/i', $authHeader, $m)) {
        return trim($m[1]);
    }
    return '';
}

function respondJson(array $payload, int $statusCode = 200): void {
    http_response_code($statusCode);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE);
    exit;
}

function requirePostAndCors(): void {
    header("Content-Type: application/json; charset=UTF-8");
    header("Access-Control-Allow-Origin: *");
    header("Access-Control-Allow-Methods: POST, OPTIONS");
    header("Access-Control-Allow-Headers: Content-Type, Authorization");

    if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
        http_response_code(200);
        exit;
    }

    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        respondJson(array("success" => false, "error" => "Only POST is allowed"), 405);
    }
}

function requireAuthUser(PDO $pdo): array {
    $token = getBearerToken();
    if ($token === '') {
        respondJson(array("success" => false, "error" => "No token provided"), 401);
    }

    $stmt = $pdo->prepare("
        SELECT u.id, u.email, u.name, u.provider
        FROM users u
        JOIN user_tokens t ON t.user_id = u.id
        WHERE t.token = ? AND t.expires_at > NOW()
        LIMIT 1
    ");
    $stmt->execute(array($token));
    $user = $stmt->fetch();

    if (!$user) {
        respondJson(array("success" => false, "error" => "Invalid or expired token"), 401);
    }

    return $user;
}

function boolFlag($value): int {
    return filter_var($value, FILTER_VALIDATE_BOOLEAN) ? 1 : 0;
}

function normalizePointCondition(string $value): string {
    $allowed = array('EXCELLENT', 'MEDIUM', 'BAD');
    $upper = strtoupper(trim($value));
    return in_array($upper, $allowed, true) ? $upper : 'MEDIUM';
}

function normalizeSkillLevel(string $value): string {
    $allowed = array('BEGINNER', 'INTERMEDIATE', 'ADVANCED');
    $upper = strtoupper(trim($value));
    return in_array($upper, $allowed, true) ? $upper : 'BEGINNER';
}

function normalizeEventStatus(string $value): string {
    $allowed = array('PLANNED', 'COMPLETED', 'CANCELLED');
    $upper = strtoupper(trim($value));
    return in_array($upper, $allowed, true) ? $upper : 'PLANNED';
}

function normalizeGroundCategory(string $value): string {
    $allowed = array('WORKOUT', 'PULLUP_BARS', 'RUNNING', 'STRETCHING');
    $upper = strtoupper(trim($value));
    return in_array($upper, $allowed, true) ? $upper : 'WORKOUT';
}

function normalizeNoiseLevel(string $value): string {
    $allowed = array('LOW', 'MEDIUM', 'HIGH');
    $upper = strtoupper(trim($value));
    return in_array($upper, $allowed, true) ? $upper : 'MEDIUM';
}

function columnExists(PDO $pdo, string $table, string $column): bool {
    $stmt = $pdo->prepare("
        SELECT COUNT(*) AS c
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = ?
          AND COLUMN_NAME = ?
    ");
    $stmt->execute(array($table, $column));
    $row = $stmt->fetch();
    return ((int)($row['c'] ?? 0)) > 0;
}

function tableExists(PDO $pdo, string $table): bool {
    $stmt = $pdo->prepare("
        SELECT COUNT(*) AS c
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = ?
    ");
    $stmt->execute(array($table));
    $row = $stmt->fetch();
    return ((int)($row['c'] ?? 0)) > 0;
}

function requestScheme(): string {
    $forwardedProto = trim((string)($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? ''));
    if ($forwardedProto !== '') {
        $parts = explode(',', $forwardedProto);
        return strtolower(trim((string)$parts[0])) === 'https' ? 'https' : 'http';
    }
    $https = strtolower((string)($_SERVER['HTTPS'] ?? ''));
    if ($https !== '' && $https !== 'off' && $https !== '0') {
        return 'https';
    }
    return ((string)($_SERVER['SERVER_PORT'] ?? '') === '443') ? 'https' : 'http';
}

function apiBasePath(): string {
    $script = trim((string)($_SERVER['SCRIPT_NAME'] ?? ''), '/');
    if ($script === '') return '/api';
    $parts = explode('/', $script);
    return '/' . trim((string)($parts[0] ?? 'api'));
}

function publicApiUrl(string $relativePath): string {
    $host = trim((string)($_SERVER['HTTP_HOST'] ?? ''));
    $relative = ltrim($relativePath, '/');
    if ($host === '') return '/' . $relative;
    return requestScheme() . '://' . $host . apiBasePath() . '/' . $relative;
}

function storeBase64Image(string $raw, string $prefix = 'img'): ?string {
    $input = trim($raw);
    if ($input === '') return null;

    $mime = null;
    $payload = $input;
    if (preg_match('/^data:(image\/[a-zA-Z0-9.+-]+);base64,(.+)$/', $input, $m)) {
        $mime = strtolower((string)$m[1]);
        $payload = (string)$m[2];
    }

    $payload = preg_replace('/\s+/', '', $payload ?? '');
    if ($payload === '') return null;

    $binary = base64_decode($payload, true);
    if ($binary === false) return null;
    if (strlen($binary) > 10 * 1024 * 1024) return null;

    $allowed = array(
        'image/jpeg' => 'jpg',
        'image/jpg' => 'jpg',
        'image/png' => 'png',
        'image/webp' => 'webp'
    );

    if ($mime === null || !isset($allowed[$mime])) {
        $finfo = finfo_open(FILEINFO_MIME_TYPE);
        $detected = $finfo ? (string)finfo_buffer($finfo, $binary) : '';
        if ($finfo) finfo_close($finfo);
        $mime = strtolower($detected);
        if (!isset($allowed[$mime])) return null;
    }

    $ext = $allowed[$mime];
    $safePrefix = preg_replace('/[^a-zA-Z0-9_]+/', '_', $prefix);
    $fileName = $safePrefix . '_' . date('Ymd_His') . '_' . bin2hex(random_bytes(6)) . '.' . $ext;

    $uploadsDir = dirname(__DIR__) . '/uploads';
    if (!is_dir($uploadsDir) && !mkdir($uploadsDir, 0775, true) && !is_dir($uploadsDir)) {
        return null;
    }

    $targetPath = $uploadsDir . '/' . $fileName;
    if (@file_put_contents($targetPath, $binary) === false) {
        return null;
    }

    return publicApiUrl('uploads/' . $fileName);
}

function syncEventsLifecycle(PDO $pdo): void {
    if (!tableExists($pdo, 'events') || !tableExists($pdo, 'event_participants')) {
        return;
    }

    $hasUserProfiles = tableExists($pdo, 'user_profiles');
    $hasVisited = $hasUserProfiles && columnExists($pdo, 'user_profiles', 'total_visited');
    $hasReliability = $hasUserProfiles && columnExists($pdo, 'user_profiles', 'reliability_points');
    $hasRating = $hasUserProfiles && columnExists($pdo, 'user_profiles', 'rating');

    $endedStmt = $pdo->query("
        SELECT e.id
        FROM events e
        WHERE e.status = 'PLANNED'
          AND DATE_ADD(e.start_time, INTERVAL e.duration_minutes MINUTE) <= NOW()
    ");
    $endedIds = $endedStmt ? $endedStmt->fetchAll(PDO::FETCH_COLUMN) : array();

    foreach ($endedIds as $eventIdRaw) {
        $eventId = (int)$eventIdRaw;
        if ($eventId <= 0) continue;

        $pdo->beginTransaction();
        try {
            $markCompleted = $pdo->prepare("
                UPDATE events
                SET status = 'COMPLETED'
                WHERE id = ? AND status = 'PLANNED'
            ");
            $markCompleted->execute(array($eventId));

            if ($markCompleted->rowCount() > 0 && $hasUserProfiles && ($hasVisited || $hasReliability || $hasRating)) {
                $participantStmt = $pdo->prepare("
                    SELECT DISTINCT user_id
                    FROM event_participants
                    WHERE event_id = ?
                ");
                $participantStmt->execute(array($eventId));
                $participantIds = $participantStmt->fetchAll(PDO::FETCH_COLUMN);

                foreach ($participantIds as $userIdRaw) {
                    $userId = (int)$userIdRaw;
                    if ($userId <= 0) continue;

                    $setParts = array();
                    if ($hasVisited) {
                        $setParts[] = "total_visited = total_visited + 1";
                    }
                    if ($hasReliability) {
                        $setParts[] = "reliability_points = LEAST(100, reliability_points + 1)";
                    }
                    if ($hasRating) {
                        $setParts[] = "rating = LEAST(100, COALESCE(rating, 0) + 1)";
                    }
                    if (!empty($setParts)) {
                        $up = $pdo->prepare("UPDATE user_profiles SET " . implode(', ', $setParts) . " WHERE id = ?");
                        $up->execute(array($userId));
                    }
                }
            }

            $pdo->commit();
        } catch (Exception $e) {
            if ($pdo->inTransaction()) $pdo->rollBack();
        }
    }

    $emptyStmt = $pdo->query("
        SELECT e.id
        FROM events e
        LEFT JOIN event_participants ep ON ep.event_id = e.id
        WHERE e.status = 'PLANNED'
        GROUP BY e.id
        HAVING COUNT(ep.user_id) = 0
    ");
    $emptyIds = $emptyStmt ? $emptyStmt->fetchAll(PDO::FETCH_COLUMN) : array();
    if (!empty($emptyIds)) {
        $deleteEvent = $pdo->prepare("DELETE FROM events WHERE id = ?");
        foreach ($emptyIds as $eventIdRaw) {
            $eventId = (int)$eventIdRaw;
            if ($eventId <= 0) continue;
            $deleteEvent->execute(array($eventId));
        }
    }
}
