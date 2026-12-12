# ChantierLink

Organising small renovation jobs: client requests, workers' tasks, progress and planned cost.

> Demonstration prototype. All data is fictitious.

## Principle: no code runs without the user knowing

- The client website is plain HTML, **without JavaScript** (its CSP forbids any script).
- Organizers and workers deliberately install a compiled, open-source application.
- Released versions are built by GitHub Actions and published with SHA-256 checksums.

## What this version does

| Who | Action |
|---|---|
| Client | sends a work request on the website |
| Organizer | reads requests, creates and assigns tasks, follows progress and planned cost |
| Worker | sees their tasks, accepts or declines them, reports progress |

![Organizer application](docs/organizer.png)
![Worker application](docs/worker.png)
![Client website](docs/site.png)

## Architecture

    Browser (HTML) ─┐
    Organizer app ──┼── HTTPS ──> PHP server ──> PostgreSQL
    Worker app ─────┘

The applications never connect to the database directly.
Server: PHP 8, no framework. Applications: Java 21 (Swing), no external libraries.

## Run locally (Linux or macOS)

Requires PostgreSQL, PHP 8 (pdo_pgsql and mbstring extensions) and JDK 21.

    createdb chantierlink
    psql -d chantierlink -f db/schema.sql
    export DB_USER="$USER"            # adjust DB_DSN and DB_PASSWORD if needed
    export DEMO_PASSWORD='choose-a-password'
    php server/seed.php               # accounts: manager, paul, ines
    php -S localhost:8080 server/public/index.php

In another terminal:

    scripts/build.sh
    java -jar dist/chantierlink-organizer.jar
    java -jar dist/chantierlink-worker.jar

End-to-end test (disposable database, server running): `python3 tests/e2e.py`

## Known limitations

- Prototype: do not expose it on the internet as is (no limit on sign-in attempts,
  no spam protection on the form, PHP development server).
- No sign-out (tokens expire after 12 hours), no account management screen.
- The applications need Java 21 installed; there is no installer yet.

## Ideas for later

Android app, offline mode, detailed material lists, stock and subcontractors.

Licence: MIT.
