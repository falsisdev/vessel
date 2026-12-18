import type { APIRoute } from 'astro';
import { getAdminFromCookies } from '@/lib/auth';
import { runHealthChecksForAll } from '@/lib/health';

export const POST: APIRoute = async ({ cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });

  const results = await runHealthChecksForAll();
  return new Response(JSON.stringify({ ok: true, checked: results.length, results }), {
    headers: { 'Content-Type': 'application/json' },
  });
};
