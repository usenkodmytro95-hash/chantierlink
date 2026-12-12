<?php
declare(strict_types=1);

final class ApiError extends RuntimeException
{
    public function __construct(public int $status, string $message)
    {
        parent::__construct($message);
    }
}

function input(string $name): string
{
    $value = $_POST[$name] ?? '';
    if (!is_string($value) || trim($value) === '') {
        throw new ApiError(422, "Missing field: $name");
    }
    return trim($value);
}

function number(string $name, float $max): float
{
    $value = str_replace(',', '.', input($name));
    if (!is_numeric($value) || (float)$value < 0 || (float)$value > $max) {
        throw new ApiError(422, "Invalid number: $name");
    }
    return (float)$value;
}

function current_user(?string $role = null): array
{
    if (!preg_match('/^Bearer ([a-f0-9]{64})$/', $_SERVER['HTTP_AUTHORIZATION'] ?? '', $match)) {
        throw new ApiError(401, 'Sign-in required');
    }
    $user = query('SELECT u.id, u.name, u.role FROM tokens t JOIN users u ON u.id = t.user_id
                   WHERE t.token_hash = ? AND t.expires_at > now()', [hash('sha256', $match[1])])->fetch();
    if (!$user) {
        throw new ApiError(401, 'Session expired');
    }
    if ($role !== null && $user['role'] !== $role) {
        throw new ApiError(403, 'Action not allowed');
    }
    return $user;
}

function login(): array
{
    $user = query('SELECT * FROM users WHERE login = ?', [input('login')])->fetch();
    if (!$user || !password_verify(input('password'), $user['password_hash'])) {
        throw new ApiError(401, 'Wrong login or password');
    }
    $token = bin2hex(random_bytes(32));
    query("INSERT INTO tokens VALUES (?, ?, now() + interval '12 hours')", [hash('sha256', $token), $user['id']]);
    return ['token' => $token, 'name' => $user['name'], 'role' => $user['role']];
}

function list_tasks(): array
{
    $user = current_user();
    $sql = 'SELECT t.id, t.title, t.work_date, t.hours, t.hourly_rate, t.materials, t.status, t.progress,
                   round(t.hours * t.hourly_rate + t.materials, 2) AS cost,
                   u.name AS worker, r.address, r.client_name
            FROM tasks t JOIN users u ON u.id = t.worker_id JOIN requests r ON r.id = t.request_id';
    if ($user['role'] === 'worker') {
        // A worker sees only their own tasks, without prices for the client.
        $rows = query("$sql WHERE t.worker_id = ? ORDER BY t.work_date, t.id", [$user['id']])->fetchAll();
        return array_map(fn($row) => array_diff_key($row, array_flip(['hourly_rate', 'materials', 'cost', 'client_name'])), $rows);
    }
    return query("$sql ORDER BY t.work_date, t.id")->fetchAll();
}

function create_task(): array
{
    current_user('organizer');
    $date = input('work_date');
    $parsed = DateTime::createFromFormat('!Y-m-d', $date);
    if (!$parsed || $parsed->format('Y-m-d') !== $date) {
        throw new ApiError(422, 'Invalid date (YYYY-MM-DD)');
    }
    $title = input('title');
    if (mb_strlen($title) > 200) {
        throw new ApiError(422, 'Title too long');
    }
    $request = (int)input('request_id');
    $worker = (int)input('worker_id');
    if (!query('SELECT 1 FROM requests WHERE id = ?', [$request])->fetch()) {
        throw new ApiError(422, 'Unknown request');
    }
    if (!query("SELECT 1 FROM users WHERE id = ? AND role = 'worker'", [$worker])->fetch()) {
        throw new ApiError(422, 'Unknown worker');
    }
    $id = query('INSERT INTO tasks (request_id, worker_id, title, work_date, hours, hourly_rate, materials)
                 VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id',
        [$request, $worker, $title, $date, number('hours', 1000), number('hourly_rate', 1000), number('materials', 1000000)]
    )->fetchColumn();
    return ['id' => $id];
}

/** The WHERE clause checks owner and current status in one atomic step. */
function change_task(int $id, string $action): array
{
    $user = current_user('worker');
    if ($action === 'respond') {
        $answer = input('answer');
        if (!in_array($answer, ['accepted', 'declined'], true)) {
            throw new ApiError(422, 'Invalid answer');
        }
        $done = query("UPDATE tasks SET status = ? WHERE id = ? AND worker_id = ? AND status = 'proposed'",
            [$answer, $id, $user['id']]);
    } else {
        $progress = (int)number('progress', 100);
        $done = query("UPDATE tasks SET progress = ?, status = ? WHERE id = ? AND worker_id = ? AND status IN ('accepted','done')",
            [$progress, $progress === 100 ? 'done' : 'accepted', $id, $user['id']]);
    }
    if ($done->rowCount() !== 1) {
        throw new ApiError(409, 'This action is not available for this task');
    }
    return ['ok' => true];
}

function api(string $method, string $path): void
{
    header('Content-Type: application/json; charset=utf-8');
    try {
        $result = match (true) {
            $method === 'POST' && $path === '/api/login' => login(),
            $method === 'GET' && $path === '/api/tasks' => list_tasks(),
            $method === 'POST' && $path === '/api/tasks' => create_task(),
            $method === 'GET' && $path === '/api/workers' => current_user('organizer')
                ? query("SELECT id, name FROM users WHERE role = 'worker' ORDER BY name")->fetchAll() : [],
            $method === 'GET' && $path === '/api/requests' => current_user('organizer')
                ? query('SELECT id, client_name, contact, address, description FROM requests ORDER BY id DESC')->fetchAll() : [],
            $method === 'POST' && preg_match('#^/api/tasks/(\d{1,9})/(respond|progress)$#', $path, $m) === 1
                => change_task((int)$m[1], $m[2]),
            default => throw new ApiError(404, 'Unknown address'),
        };
    } catch (ApiError $error) {
        http_response_code($error->status);
        $result = ['error' => $error->getMessage()];
    }
    echo json_encode($result, JSON_UNESCAPED_UNICODE);
}
