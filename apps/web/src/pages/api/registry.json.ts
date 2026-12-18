import type { APIRoute } from 'astro';
import { buildRegistryFromDb } from '@/lib/gist';

export const GET: APIRoute = async () => {
  const registry = await buildRegistryFromDb();
  return new Response(JSON.stringify(registry, null, 2), {
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Access-Control-Allow-Origin': '*',
      'Cache-Control': 'public, s-maxage=120, stale-while-revalidate=600',
    },
  });
};
