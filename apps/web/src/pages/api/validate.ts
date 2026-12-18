import type { APIRoute } from 'astro';
import { z } from 'zod';
import { validateAddonSource } from '@/lib/manifest';
import { checkRateLimit, getClientIp } from '@/lib/turnstile';

const bodySchema = z.object({
  url: z.string().min(3).max(500),
});

export const POST: APIRoute = async ({ request }) => {
  const ip = getClientIp(request);
  if (!checkRateLimit(`validate:${ip}`, 15, 60_000)) {
    return new Response(
      JSON.stringify({ error: 'Too many validation requests. Please wait a minute.' }),
      { status: 429, headers: { 'Content-Type': 'application/json' } }
    );
  }

  let parsedBody: z.infer<typeof bodySchema>;
  try {
    parsedBody = bodySchema.parse(await request.json());
  } catch {
    return new Response(JSON.stringify({ error: 'Provide a valid source URL.' }), {
      status: 400,
      headers: { 'Content-Type': 'application/json' },
    });
  }

  const result = await validateAddonSource(parsedBody.url);
  return new Response(JSON.stringify(result), {
    headers: { 'Content-Type': 'application/json' },
  });
};
