import type { APIRoute } from 'astro';
import { eq } from 'drizzle-orm';
import { z } from 'zod';
import { getAdminFromCookies } from '@/lib/auth';
import { addons, getDb, submissions } from '@/lib/db';
import { syncRegistryToGist } from '@/lib/gist';
import {
  isValidShortcode,
  normalizeShortcode,
  safeJsonParse,
  slugify,
  type ValidationResult,
} from '@/lib/types';

const reviewSchema = z.object({
  decision: z.enum(['approve', 'reject']),
  reviewNote: z.string().max(500).optional(),
  approvedShortcode: z.string().max(32).optional(),
  trustBadge: z.enum(['official', 'community']).optional(),
  featured: z.boolean().optional(),
});

export const POST: APIRoute = async ({ params, request, cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) {
    return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });
  }

  const id = Number(params.id);
  if (!Number.isInteger(id) || id <= 0) {
    return new Response(JSON.stringify({ error: 'Invalid submission ID' }), { status: 400 });
  }

  let body: z.infer<typeof reviewSchema>;
  try {
    body = reviewSchema.parse(await request.json());
  } catch {
    return new Response(JSON.stringify({ error: 'Invalid review payload' }), { status: 400 });
  }

  const db = getDb();
  const found = await db.select().from(submissions).where(eq(submissions.id, id)).limit(1);
  const sub = found[0];
  if (!sub) {
    return new Response(JSON.stringify({ error: 'Submission not found' }), { status: 404 });
  }

  const nowIso = new Date().toISOString();

  if (body.decision === 'reject') {
    await db
      .update(submissions)
      .set({
        status: 'rejected',
        reviewNote: body.reviewNote?.trim() || null,
        reviewedAt: nowIso,
      })
      .where(eq(submissions.id, id));

    return new Response(JSON.stringify({ ok: true, status: 'rejected' }), {
      headers: { 'Content-Type': 'application/json' },
    });
  }

  // Approve flow
  const rawShortcode =
    body.approvedShortcode !== undefined
      ? normalizeShortcode(body.approvedShortcode)
      : normalizeShortcode(sub.requestedShortcode || '');

  if (rawShortcode && !isValidShortcode(rawShortcode)) {
    return new Response(JSON.stringify({ error: 'Invalid shortcode format.' }), { status: 400 });
  }

  const validation = safeJsonParse<Partial<ValidationResult>>(sub.validationSnapshotJson, {});
  const existingBySource = await db
    .select()
    .from(addons)
    .where(eq(addons.sourceUrl, sub.sourceUrl))
    .limit(1);

  if (existingBySource.length > 0) {
    const existing = existingBySource[0]!;
    const currentCodes = safeJsonParse<string[]>(existing.shortcodesJson, []);
    if (rawShortcode && !currentCodes.includes(rawShortcode)) {
      currentCodes.push(rawShortcode);
      currentCodes.sort();
    }
    await db
      .update(addons)
      .set({
        shortcodesJson: JSON.stringify(currentCodes),
        trustBadge: body.trustBadge || existing.trustBadge,
        featured: body.featured !== undefined ? (body.featured ? 1 : 0) : existing.featured,
        updatedAt: nowIso,
      })
      .where(eq(addons.id, existing.id));
  } else {
    let baseSlug = slugify(rawShortcode || sub.name);
    const slugConflict = await db.select().from(addons).where(eq(addons.slug, baseSlug)).limit(1);
    if (slugConflict.length > 0) {
      baseSlug = `${baseSlug}-${Date.now().toString(36).slice(-4)}`;
    }

    await db.insert(addons).values({
      slug: baseSlug,
      name: sub.name,
      description: sub.description,
      sourceUrl: sub.sourceUrl,
      sourceType: sub.sourceType || validation.sourceType || 'vessel_repo',
      shortcodesJson: JSON.stringify(rawShortcode ? [rawShortcode] : []),
      trustBadge: body.trustBadge || 'community',
      categoriesJson: sub.categoriesJson,
      languagesJson: sub.languagesJson,
      iconUrl: validation.iconUrl ?? null,
      author: sub.authorName,
      websiteUrl: validation.websiteUrl ?? null,
      pluginCount: Math.max(1, validation.pluginCount || 1),
      pluginsSnapshotJson: JSON.stringify(validation.plugins || []),
      domainsJson: JSON.stringify(validation.domains || []),
      healthStatus: 'online',
      lastCheckedAt: nowIso,
      lastHttpStatus: validation.httpStatus ?? 200,
      featured: body.featured ? 1 : 0,
      createdAt: nowIso,
      updatedAt: nowIso,
    });
  }

  await db
    .update(submissions)
    .set({
      status: 'approved',
      reviewNote: body.reviewNote?.trim() || null,
      reviewedAt: nowIso,
    })
    .where(eq(submissions.id, id));

  let gistSync: { ok: boolean; error?: string; count: number } | null = null;
  if (rawShortcode) {
    gistSync = await syncRegistryToGist();
  }

  return new Response(
    JSON.stringify({
      ok: true,
      status: 'approved',
      gistSync,
    }),
    { headers: { 'Content-Type': 'application/json' } }
  );
};
