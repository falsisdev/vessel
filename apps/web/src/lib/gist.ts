import { getDb, addons } from './db';
import { env } from './env';
import { safeJsonParse } from './types';

/**
 * Exact format consumed by Vessel's Rust `RegistryIndex` (`crates/vessel-domain/src/plugin.rs`).
 */
export interface RegistryDocument {
  schemaVersion: number;
  updatedAt: string;
  codes: Record<string, string>;
}

/**
 * Builds the canonical Vessel shortcode registry from all approved addons in Turso.
 */
export async function buildRegistryFromDb(): Promise<RegistryDocument> {
  const db = getDb();
  const rows = await db.select().from(addons);
  const map: Record<string, string> = {};

  for (const row of rows) {
    const codes = safeJsonParse<string[]>(row.shortcodesJson, []);
    for (const raw of codes) {
      const code = raw.trim().toLowerCase();
      if (code) {
        map[code] = row.sourceUrl;
      }
    }
  }

  const sorted: Record<string, string> = {};
  for (const key of Object.keys(map).sort()) {
    sorted[key] = map[key]!;
  }

  return {
    schemaVersion: 1,
    updatedAt: new Date().toISOString().replace(/\.\d{3}Z$/, 'Z'),
    codes: sorted,
  };
}

/**
 * Fetches the current live GitHub Gist shortcode map (used for initial seeding or inspection).
 */
export async function fetchLiveGistShortcodes(): Promise<Record<string, string>> {
  const gistId = env.gistId;
  const url = `https://gist.githubusercontent.com/falsisdev/${gistId}/raw`;
  try {
    const res = await fetch(url, {
      headers: { 'User-Agent': 'vessel-web/1.0' },
      signal: AbortSignal.timeout(8000),
    });
    if (!res.ok) return {};
    const json = (await res.json()) as Record<string, unknown>;
    if (json && typeof json.codes === 'object' && json.codes !== null) {
      return json.codes as Record<string, string>;
    }
    if (json && typeof json.shortcodes === 'object' && json.shortcodes !== null) {
      return json.shortcodes as Record<string, string>;
    }
    return {};
  } catch {
    return {};
  }
}

/**
 * Pushes the compiled shortcode registry to the official GitHub Gist so existing
 * Vessel apps receive new shortcodes immediately without an app update.
 */
export async function syncRegistryToGist(): Promise<{ ok: boolean; error?: string; count: number }> {
  const registry = await buildRegistryFromDb();
  const count = Object.keys(registry.codes).length;
  const token = env.githubGistToken;
  const gistId = env.gistId;

  if (!token || !gistId) {
    return { ok: false, error: 'GITHUB_GIST_TOKEN or GIST_ID is not configured.', count };
  }

  try {
    const getRes = await fetch(`https://api.github.com/gists/${gistId}`, {
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'application/vnd.github+json',
        'User-Agent': 'vessel-web/1.0',
      },
      signal: AbortSignal.timeout(10000),
    });

    let filename = 'registry.json';
    if (getRes.ok) {
      const gistData = (await getRes.json()) as { files?: Record<string, unknown> };
      const firstFile = Object.keys(gistData.files || {})[0];
      if (firstFile) filename = firstFile;
    }

    const content = JSON.stringify(registry, null, 2);

    const patchRes = await fetch(`https://api.github.com/gists/${gistId}`, {
      method: 'PATCH',
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'application/vnd.github+json',
        'Content-Type': 'application/json',
        'User-Agent': 'vessel-web/1.0',
      },
      body: JSON.stringify({
        files: {
          [filename]: { content },
        },
      }),
      signal: AbortSignal.timeout(10000),
    });

    if (!patchRes.ok) {
      const text = await patchRes.text().catch(() => '');
      return {
        ok: false,
        error: `GitHub Gist PATCH failed (${patchRes.status}): ${text.slice(0, 160)}`,
        count,
      };
    }

    return { ok: true, count };
  } catch (err) {
    return {
      ok: false,
      error: err instanceof Error ? err.message : 'Unknown Gist sync error',
      count,
    };
  }
}
