-- Persistent offline media metadata snapshots for downloaded movies and series.
CREATE TABLE IF NOT EXISTS offline_media_metadata (
    plugin_id    TEXT NOT NULL,
    native_id    TEXT NOT NULL,
    payload_json TEXT NOT NULL,
    updated_at   TEXT NOT NULL,
    PRIMARY KEY (plugin_id, native_id)
);
