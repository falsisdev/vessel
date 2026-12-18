import 'dotenv/config';
import { eq } from 'drizzle-orm';
import { addons, getDb } from '../src/lib/db';
import { fetchLiveGistShortcodes } from '../src/lib/gist';
import { validateAddonSource } from '../src/lib/manifest';
import { slugify } from '../src/lib/types';

const FALLBACK_SHORTCODES: Record<string, string> = {
  anthology: 'gh:falsisdev/anthology-vessel',
  tr: 'gh:falsisdev/anthology-vessel',
  cinemata: 'https://v3-cinemeta.strem.io/manifest.json',
  hexion: 'https://raw.githubusercontent.com/miscomisco/eclipsia-vessel/refs/heads/main/repo.json',
};

const OFFICIAL_SOURCES = new Set([
  'gh:falsisdev/beacon',
  'gh:falsisdev/anthology-vessel',
  'https://v3-cinemeta.strem.io/manifest.json',
]);

async function main() {
  const db = getDb();
  // Clean up any malformed earlier seed entry
  await db.delete(addons).where(eq(addons.slug, 'updatedat'));
  const liveMap = await fetchLiveGistShortcodes();
  const merged = Object.keys(liveMap).length > 0 ? liveMap : FALLBACK_SHORTCODES;

  // Group shortcodes pointing to the same sourceUrl
  const grouped = new Map<string, string[]>();
  for (const [code, sourceUrl] of Object.entries(merged)) {
    const cleanUrl = sourceUrl.trim();
    const list = grouped.get(cleanUrl) || [];
    list.push(code.trim().toLowerCase());
    grouped.set(cleanUrl, list);
  }

  for (const [sourceUrl, codes] of grouped.entries()) {
    codes.sort();
    console.log(`Validating ${sourceUrl} (${codes.join(', ')})...`);
    const validation = await validateAddonSource(sourceUrl);
    const nowIso = new Date().toISOString();
    const name = validation.name || codes[0] || 'Vessel Addon';
    const slug = slugify(codes[0] || name);
    const trustBadge = OFFICIAL_SOURCES.has(sourceUrl) ? 'official' : 'community';

    const existing = await db.select().from(addons).where(eq(addons.sourceUrl, sourceUrl)).limit(1);

    const payload = {
      name,
      description:
        validation.description ||
        (trustBadge === 'official'
          ? 'Official curated source for Vessel.'
          : 'Community repository registered in the Vessel Shortcode Store.'),
      sourceType: validation.sourceType || 'vessel_repo',
      shortcodesJson: JSON.stringify(codes),
      trustBadge,
      categoriesJson: JSON.stringify(
        validation.categories.length > 0 ? validation.categories : ['movie', 'series']
      ),
      languagesJson: JSON.stringify(
        validation.languages.length > 0 ? validation.languages : ['en']
      ),
      iconUrl: validation.iconUrl,
      author: validation.author || 'Community',
      websiteUrl: validation.websiteUrl,
      pluginCount: Math.max(1, validation.pluginCount),
      pluginsSnapshotJson: JSON.stringify(validation.plugins),
      domainsJson: JSON.stringify(validation.domains),
      healthStatus: validation.valid ? 'online' : 'offline',
      lastCheckedAt: nowIso,
      lastHttpStatus: validation.httpStatus,
      featured: trustBadge === 'official' ? 1 : 0,
      updatedAt: nowIso,
    };

    if (existing.length > 0) {
      await db.update(addons).set(payload).where(eq(addons.id, existing[0]!.id));
      console.log(`  Updated ${slug} (${validation.pluginCount} plugins, ${payload.healthStatus})`);
    } else {
      await db.insert(addons).values({
        slug,
        sourceUrl,
        ...payload,
        createdAt: nowIso,
      });
      console.log(`  Inserted ${slug} (${validation.pluginCount} plugins, ${payload.healthStatus})`);
    }
  }

  console.log('Seed completed.');
}

main().catch((err) => {
  console.error('Seed failed:', err);
  process.exit(1);
});
