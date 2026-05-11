-- Onde telemetry receiver D1 schema (MANUAL_ACTIONS §9).
--
-- One table for both Witness and Store snapshots; the `side` column
-- discriminates. snapshots are append-only — no UPDATE/DELETE paths
-- in the worker. If a customer rotates instance_id (data dir wiped),
-- the new id appears as a fresh stream of rows alongside the old one.
--
-- Apply with: wrangler d1 execute onde-telemetry --file=schema.sql

CREATE TABLE IF NOT EXISTS telemetry_snapshots (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    received_at         TEXT    NOT NULL,    -- ISO-8601 UTC, set by worker
    side                TEXT    NOT NULL CHECK (side IN ('witness', 'store')),
    instance_id         TEXT    NOT NULL,    -- UUIDv4 from customer node
    version             TEXT    NOT NULL,    -- e.g. '0.1.0-kafka'
    topic_count         INTEGER NOT NULL CHECK (topic_count >= 0),
    event_volume_bucket TEXT    NOT NULL,    -- log bucket label
    error_count         INTEGER NOT NULL CHECK (error_count >= 0),
    source_ip           TEXT,                -- CF-Connecting-IP, optional
    request_id          TEXT                 -- CF-Ray, debugging only
);

CREATE INDEX IF NOT EXISTS idx_telemetry_side_time
    ON telemetry_snapshots (side, received_at DESC);

CREATE INDEX IF NOT EXISTS idx_telemetry_instance_time
    ON telemetry_snapshots (instance_id, received_at DESC);
