import type { APIRoute } from 'astro';
import { env } from '@/lib/env';
import { runHealthChecksForAll } from '@/lib/health';

export const GET: APIRoute = async ({ request }) => {
  const auth = request.headers.get('authorization');
  if (!env.cronSecret || auth !== `Bearer ${env.cronSecret}`) {
    return new Response(JSON.stringify({ error: 'Unauthorized cron request' }), { status: 401 });
  }

  const results = await runHealthChecksForAll();
  return new Response(JSON.stringify({ ok: true, checked: results.length, results }), {
    headers: { 'Content-Type': 'application/json' },
  });
};
