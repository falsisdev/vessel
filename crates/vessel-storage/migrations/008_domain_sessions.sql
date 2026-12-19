-- Persistent WebView / Cloudflare domain sessions (Cookie + User-Agent + TTL).
CREATE TABLE IF NOT EXISTS domain_sessions (
    host          TEXT PRIMARY KEY,
    cookie_header TEXT NOT NULL,
    user_agent    TEXT NOT NULL,
    created_at    TEXT NOT NULL,
    expires_at    TEXT NOT NULL,
    updated_at    TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_domain_sessions_expires_at
    ON domain_sessions (expires_at);
