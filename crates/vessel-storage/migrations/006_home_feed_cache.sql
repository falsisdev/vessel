-- Migration 006: Persistent stale-while-revalidate (SWR) home feed cache for instant startup and stable catalog rendering.
CREATE TABLE IF NOT EXISTS home_feed_cache (
    plugin_id TEXT NOT NULL,
    cursor TEXT NOT NULL DEFAULT '',
    feed_json TEXT NOT NULL,
    cached_at_epoch_ms INTEGER NOT NULL,
    PRIMARY KEY (plugin_id, cursor)
);
