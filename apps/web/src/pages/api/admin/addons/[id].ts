import type { APIRoute } from 'astro';
import { eq } from 'drizzle-orm';
import { z } from 'zod';
import { getAdminFromCookies } from '@/lib/auth';
import { addons, getDb } from '@/lib/db';
import { syncRegistryToGist } from '@/lib/gist';
import { isValidShortcode, normalizeShortcode } from '@/lib/types';

const patchSchema = z.object({
  name: z.string().min(2).max(100).optional(),
  description: z.string().max(600).optional(),
  shortcodes: z.array(z.string()).optional(),
  trustBadge: z.enum(['official', 'community']).optional(),
  featured: z.boolean().optional(),
});

export const PATCH: APIRoute = async ({ params, request, cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });

  const id = Number(params.id);
  if (!Number.isInteger(id) || id <= 0) {
    return new Response(JSON.stringify({ error: 'Invalid addon ID' }), { status: 400 });
  }

  let body: z.infer<typeof patchSchema>;
  try {
    body = patchSchema.parse(await request.json());
  } catch {
    return new Response(JSON.stringify({ error: 'Invalid payload' }), { status: 400 });
  }

  const updateSet: Record<string, unknown> = {
    updatedAt: new Date().toISOString(),
  };

  let shouldSyncGist = false;
  if (body.name !== undefined) updateSet.name = body.name.trim();
  if (body.description !== undefined) updateSet.description = body.description.trim();
  if (body.trustBadge !== undefined) updateSet.trustBadge = body.trustBadge;
  if (body.featured !== undefined) updateSet.featured = body.featured ? 1 : 0;
  if (body.shortcodes !== undefined) {
    const cleanCodes = Array.from(
      new Set(body.shortcodes.map(normalizeShortcode).filter((c) => isValidShortcode(c)))
    ).sort();
    updateSet.shortcodesJson = JSON.stringify(cleanCodes);
    shouldSyncGist = true;
  }

  const db = getDb();
  await db.update(addons).set(updateSet).where(eq(addons.id, id));

  const gistSync = shouldSyncGist ? await syncRegistryToGist() : null;
  return new Response(JSON.stringify({ ok: true, gistSync }), {
    headers: { 'Content-Type': 'application/json' },
  });
};

export const DELETE: APIRoute = async ({ params, cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });

  const id = Number(params.id);
  if (!Number.isInteger(id) || id <= 0) {
    return new Response(JSON.stringify({ error: 'Invalid addon ID' }), { status: 400 });
  }

  const db = getDb();
  await db.delete(addons).where(eq(addons.id, id));
  const gistSync = await syncRegistryToGist();

  return new Response(JSON.stringify({ ok: true, gistSync }), {
    headers: { 'Content-Type': 'application/json' },
  });
};
