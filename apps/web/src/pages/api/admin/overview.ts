import type { APIRoute } from 'astro';
import { desc } from 'drizzle-orm';
import { getAdminFromCookies } from '@/lib/auth';
import { addons, getDb, submissions } from '@/lib/db';
import { addonRowToItem, safeJsonParse } from '@/lib/types';

export const GET: APIRoute = async ({ cookies }) => {
  const admin = getAdminFromCookies(cookies);
  if (!admin) {
    return new Response(JSON.stringify({ error: 'Unauthorized' }), { status: 401 });
  }

  const db = getDb();
  const [addonRows, submissionRows] = await Promise.all([
    db.select().from(addons).orderBy(desc(addons.updatedAt)),
    db.select().from(submissions).orderBy(desc(submissions.createdAt)),
  ]);

  return new Response(
    JSON.stringify({
      admin,
      addons: addonRows.map(addonRowToItem),
      submissions: submissionRows.map((s) => ({
        ...s,
        categories: safeJsonParse<string[]>(s.categoriesJson, []),
        languages: safeJsonParse<string[]>(s.languagesJson, ['en']),
        validation: safeJsonParse<Record<string, unknown>>(s.validationSnapshotJson, {}),
      })),
    }),
    { headers: { 'Content-Type': 'application/json' } }
  );
};
