import type { APIRoute } from 'astro';
import { z } from 'zod';
import { addons, getDb, submissions } from '@/lib/db';
import { expandSourceInput, validateAddonSource } from '@/lib/manifest';
import { checkRateLimit, getClientIp, verifyTurnstileToken } from '@/lib/turnstile';
import { isValidShortcode, normalizeShortcode, safeJsonParse } from '@/lib/types';

const submissionSchema = z.object({
  requestType: z.enum(['addon', 'shortcode', 'both']),
  sourceUrl: z.string().min(5).max(500),
  name: z.string().min(2).max(80).optional(),
  requestedShortcode: z.string().max(32).optional(),
  description: z.string().max(600).optional(),
  categories: z.array(z.string().max(30)).max(8).optional(),
  languages: z.array(z.string().max(12)).max(12).optional(),
  authorName: z.string().min(1).max(80),
  contact: z.string().max(160).optional(),
  notes: z.string().max(1000).optional(),
  turnstileToken: z.string().optional(),
});

export const POST: APIRoute = async ({ request }) => {
  const ip = getClientIp(request);
  if (!checkRateLimit(`submit:${ip}`, 5, 10 * 60_000)) {
    return new Response(
      JSON.stringify({ error: 'Rate limit exceeded. Please wait before submitting again.' }),
      { status: 429, headers: { 'Content-Type': 'application/json' } }
    );
  }

  let body: z.infer<typeof submissionSchema>;
  try {
    body = submissionSchema.parse(await request.json());
  } catch (err) {
    return new Response(
      JSON.stringify({
        error: 'Invalid submission payload.',
        details: err instanceof z.ZodError ? err.flatten().fieldErrors : undefined,
      }),
      { status: 400, headers: { 'Content-Type': 'application/json' } }
    );
  }

  const turnstileOk = await verifyTurnstileToken(body.turnstileToken || '', ip);
  if (!turnstileOk) {
    return new Response(
      JSON.stringify({ error: 'Bot verification failed. Please complete the Turnstile check.' }),
      { status: 400, headers: { 'Content-Type': 'application/json' } }
    );
  }

  const normalizedShortcode = body.requestedShortcode
    ? normalizeShortcode(body.requestedShortcode)
    : '';

  if (body.requestType === 'shortcode' || body.requestType === 'both') {
    if (!normalizedShortcode || !isValidShortcode(normalizedShortcode)) {
      return new Response(
        JSON.stringify({
          error:
            'Shortcode must be 2–24 lowercase characters (letters, numbers, hyphens or underscores).',
        }),
        { status: 400, headers: { 'Content-Type': 'application/json' } }
      );
    }

    // Ensure requested shortcode is not already owned by a different source
    const db = getDb();
    const allAddons = await db.select().from(addons);
    for (const row of allAddons) {
      const codes = safeJsonParse<string[]>(row.shortcodesJson, []);
      if (codes.includes(normalizedShortcode)) {
        return new Response(
          JSON.stringify({
            error: `Shortcode "${normalizedShortcode}" is already registered to ${row.name}.`,
          }),
          { status: 409, headers: { 'Content-Type': 'application/json' } }
        );
      }
    }
  }

  // Server-side live manifest validation
  const expanded = expandSourceInput(body.sourceUrl);
  const validation = await validateAddonSource(body.sourceUrl);
  if (!validation.valid) {
    return new Response(
      JSON.stringify({
        error: validation.errors[0] || 'Source URL failed live manifest validation.',
        validation,
      }),
      { status: 422, headers: { 'Content-Type': 'application/json' } }
    );
  }

  const db = getDb();
  const canonicalSource = expanded.canonicalSource || validation.resolvedUrl;
  const categories =
    body.categories && body.categories.length > 0
      ? body.categories
      : validation.categories.length > 0
        ? validation.categories
        : ['movie', 'series'];
  const languages =
    body.languages && body.languages.length > 0
      ? body.languages
      : validation.languages.length > 0
        ? validation.languages
        : ['en'];

  const [created] = await db
    .insert(submissions)
    .values({
      requestType: body.requestType,
      name: body.name?.trim() || validation.name || 'Untitled Addon',
      sourceUrl: canonicalSource,
      requestedShortcode: normalizedShortcode || null,
      sourceType: validation.sourceType || 'vessel_repo',
      description: body.description?.trim() || validation.description || '',
      categoriesJson: JSON.stringify(categories),
      languagesJson: JSON.stringify(languages),
      authorName: body.authorName.trim(),
      contact: body.contact?.trim() || null,
      notes: body.notes?.trim() || null,
      validationSnapshotJson: JSON.stringify(validation),
      status: 'pending',
    })
    .returning();

  return new Response(
    JSON.stringify({
      ok: true,
      id: created?.id,
      message: 'Submission received and verified. An administrator will review it shortly.',
      validation,
    }),
    { status: 201, headers: { 'Content-Type': 'application/json' } }
  );
};
