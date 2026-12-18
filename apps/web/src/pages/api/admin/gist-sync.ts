import type { APIRoute } from 'astro';
import { getAdminFromCookies } from '@/lib/auth';
import { syncRegistryToGist } from '@/lib/gist';

export const POST: APIRoute = async ({ cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });

  const result = await syncRegistryToGist();
  return new Response(JSON.stringify(result), {
    status: result.ok ? 200 : 502,
    headers: { 'Content-Type': 'application/json' },
  });
};
