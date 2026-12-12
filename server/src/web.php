<?php
declare(strict_types=1);

function e(string $value): string
{
    return htmlspecialchars($value, ENT_QUOTES, 'UTF-8');
}

function page(array $errors = [], array $old = [], bool $sent = false): void
{
    header('Content-Type: text/html; charset=utf-8');
    // The browser itself refuses any script on this site.
    header("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'");
    $field = fn(string $name): string => e($old[$name] ?? '');
    ?>
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>ChantierLink: request work</title>
<style>
body{font-family:system-ui,sans-serif;max-width:34rem;margin:2rem auto;padding:0 1rem;color:#222}
label{display:block;margin-top:1rem;font-weight:600}
input,textarea{width:100%;box-sizing:border-box;padding:.5rem;font:inherit}
button{margin-top:1rem;padding:.6rem 1.2rem;font:inherit}
.ok{background:#e3f4e3;padding:1rem}.error{color:#a00}
</style>
</head>
<body>
<h1>Request renovation work</h1>
<p>This page works without JavaScript.</p>
<?php if ($sent): ?><p class="ok">Thank you, your request has been recorded.</p><?php endif ?>
<?php foreach ($errors as $error): ?><p class="error"><?= e($error) ?></p><?php endforeach ?>
<form method="post" action="/request">
<label for="client_name">Name</label>
<input id="client_name" name="client_name" maxlength="100" required value="<?= $field('client_name') ?>">
<label for="contact">Phone or e-mail</label>
<input id="contact" name="contact" maxlength="100" required value="<?= $field('contact') ?>">
<label for="address">Job site address</label>
<input id="address" name="address" maxlength="200" required value="<?= $field('address') ?>">
<label for="description">Work needed</label>
<textarea id="description" name="description" rows="5" maxlength="2000" required><?= $field('description') ?></textarea>
<button type="submit">Send</button>
</form>
</body>
</html>
<?php
}

function submit_request(): void
{
    $values = [];
    $errors = [];
    foreach (['client_name' => 100, 'contact' => 100, 'address' => 200, 'description' => 2000] as $name => $max) {
        $value = $_POST[$name] ?? '';
        $value = is_string($value) ? trim($value) : '';
        if ($value === '' || mb_strlen($value) > $max) {
            $errors[$name] = "Required field or too long: $name";
        }
        $values[$name] = $value;
    }
    if ($errors) {
        http_response_code(422);
        page($errors, $values);
        return;
    }
    query('INSERT INTO requests (client_name, contact, address, description)
           VALUES (:client_name, :contact, :address, :description)', $values);
    header('Location: /?sent=1', true, 303);
}
