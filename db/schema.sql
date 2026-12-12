CREATE TABLE users (
  id            SERIAL PRIMARY KEY,
  login         TEXT NOT NULL UNIQUE,
  name          TEXT NOT NULL,
  role          TEXT NOT NULL CHECK (role IN ('organizer','worker')),
  password_hash TEXT NOT NULL
);
CREATE TABLE tokens (
  token_hash TEXT PRIMARY KEY,
  user_id    INT NOT NULL REFERENCES users ON DELETE CASCADE,
  expires_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE requests (
  id          SERIAL PRIMARY KEY,
  client_name TEXT NOT NULL,
  contact     TEXT NOT NULL,
  address     TEXT NOT NULL,
  description TEXT NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE tasks (
  id          SERIAL PRIMARY KEY,
  request_id  INT NOT NULL REFERENCES requests,
  worker_id   INT NOT NULL REFERENCES users,
  title       TEXT NOT NULL,
  work_date   DATE NOT NULL,
  hours       NUMERIC(7,2) NOT NULL CHECK (hours >= 0),
  hourly_rate NUMERIC(8,2) NOT NULL CHECK (hourly_rate >= 0),
  materials   NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (materials >= 0),
  status      TEXT NOT NULL DEFAULT 'proposed'
              CHECK (status IN ('proposed','accepted','declined','done')),
  progress    INT NOT NULL DEFAULT 0 CHECK (progress BETWEEN 0 AND 100)
);
