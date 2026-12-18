import { eq } from 'drizzle-orm';
import { addons, getDb, healthChecks, type AddonRow } from './db';
import { validateAddonSource } from './manifest';

export async function runHealthCheckForAddon(row: AddonRow) {
  const db = getDb();
  const result = await validateAddonSource(row.sourceUrl);
  const nowIso = new Date().toISOString();

  const status = result.valid
    ? result.warnings.length > 0
      ? 'degraded'
      : 'online'
    : 'offline';

  await db
    .update(addons)
    .set({
      healthStatus: status,
      lastCheckedAt: nowIso,
      lastHttpStatus: result.httpStatus,
      pluginCount: result.valid && result.pluginCount > 0 ? result.pluginCount : row.pluginCount,
      pluginsSnapshotJson:
        result.valid && result.plugins.length > 0
          ? JSON.stringify(result.plugins)
          : row.pluginsSnapshotJson,
      domainsJson:
        result.valid && result.domains.length > 0 ? JSON.stringify(result.domains) : row.domainsJson,
      updatedAt: nowIso,
    })
    .where(eq(addons.id, row.id));

  await db.insert(healthChecks).values({
    addonId: row.id,
    status,
    httpStatus: result.httpStatus,
    latencyMs: result.latencyMs,
    pluginCount: result.pluginCount,
    errorMessage: result.errors[0] ?? null,
    checkedAt: nowIso,
  });

  return {
    id: row.id,
    slug: row.slug,
    status,
    httpStatus: result.httpStatus,
    latencyMs: result.latencyMs,
    pluginCount: result.pluginCount,
  };
}

export async function runHealthChecksForAll() {
  const db = getDb();
  const allAddons = await db.select().from(addons);
  const results = [];
  for (const row of allAddons) {
    results.push(await runHealthCheckForAddon(row));
  }
  return results;
}
