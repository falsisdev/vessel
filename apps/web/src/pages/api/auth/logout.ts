import type { APIRoute } from 'astro';
import { clearAdminCookie } from '@/lib/auth';

export const POST: APIRoute = async ({ cookies }) => {
  clearAdminCookie(cookies);
  return new Response(JSON.stringify({ ok: true }), {
    headers: { 'Content-Type': 'application/json' },
  });
};
