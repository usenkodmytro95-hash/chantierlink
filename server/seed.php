<?php
// Demo data. All names and addresses are fictitious.
declare(strict_types=1);
require __DIR__ . '/src/db.php';

$password = getenv('DEMO_PASSWORD');
if (!$password) {
    exit("Set DEMO_PASSWORD before running this script.\n");
}
$hash = password_hash($password, PASSWORD_DEFAULT);
foreach ([['manager', 'Alex Example', 'organizer'], ['paul', 'Paul Demo', 'worker'], ['ines', 'Ines Demo', 'worker']] as $u) {
    query('INSERT INTO users (login, name, role, password_hash) VALUES (?, ?, ?, ?) ON CONFLICT (login) DO NOTHING', [...$u, $hash]);
}
echo "Demo accounts ready: manager, paul, ines\n";
