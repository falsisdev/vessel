import type { APIRoute } from 'astro';
import { eq, sql } from 'drizzle-orm';
import { addons, getDb } from '@/lib/db';
import { checkRateLimit, getClientIp } from '@/lib/turnstile';

export const POST: APIRoute = async ({ params, request }) => {
  const slug = params.slug?.trim();
  if (!slug) {
    return new Response(JSON.stringify({ error: 'Missing addon slug' }), { status: 400 });
  }

  const ip = getClientIp(request);
  if (!checkRateLimit(`install:${ip}:${slug}`, 5, 60_000)) {
    return new Response(JSON.stringify({ ok: true, throttled: true }), {
      headers: { 'Content-Type': 'application/json' },
    });
  }

  const db = getDb();
  const updated = await db
    .update(addons)
    .set({ installCount: sql`${addons.installCount} + 1` })
    .where(eq(addons.slug, slug))
    .returning({ installCount: addons.installCount });

  if (updated.length === 0) {
    return new Response(JSON.stringify({ error: 'Addon not found' }), { status: 404 });
  }

  return new Response(JSON.stringify({ ok: true, installCount: updated[0]!.installCount }), {
    headers: { 'Content-Type': 'application/json' },
  });
};
