<?php
declare(strict_types=1);

require __DIR__ . '/../src/db.php';
require __DIR__ . '/../src/web.php';
require __DIR__ . '/../src/api.php';

$method = $_SERVER['REQUEST_METHOD'];
$path = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH);

if (str_starts_with($path, '/api/')) {
    api($method, $path);
} elseif ($method === 'GET' && $path === '/') {
    page(sent: isset($_GET['sent']));
} elseif ($method === 'POST' && $path === '/request') {
    submit_request();
} else {
    http_response_code(404);
    echo 'Page not found';
}
