import type { APIRoute } from 'astro';
import { desc } from 'drizzle-orm';
import { addons, getDb } from '@/lib/db';
import { addonRowToItem } from '@/lib/types';

export const GET: APIRoute = async ({ url }) => {
  const db = getDb();
  const rows = await db.select().from(addons).orderBy(desc(addons.featured), desc(addons.installCount));
  let items = rows.map(addonRowToItem);

  const q = (url.searchParams.get('q') || '').trim().toLowerCase();
  const category = (url.searchParams.get('category') || '').trim().toLowerCase();
  const type = (url.searchParams.get('type') || '').trim().toLowerCase();
  const lang = (url.searchParams.get('lang') || '').trim().toLowerCase();
  const shortcodeOnly = url.searchParams.get('shortcode') === '1';
  const sort = (url.searchParams.get('sort') || 'popular').trim().toLowerCase();

  if (q) {
    items = items.filter(
      (item) =>
        item.name.toLowerCase().includes(q) ||
        item.description.toLowerCase().includes(q) ||
        item.author.toLowerCase().includes(q) ||
        item.shortcodes.some((c) => c.toLowerCase().includes(q)) ||
        item.plugins.some((p) => p.name.toLowerCase().includes(q))
    );
  }
  if (category && category !== 'all') {
    items = items.filter((item) => item.categories.includes(category));
  }
  if (type && type !== 'all') {
    items = items.filter((item) => item.sourceType === type);
  }
  if (lang && lang !== 'all') {
    items = items.filter((item) => item.languages.includes(lang));
  }
  if (shortcodeOnly) {
    items = items.filter((item) => item.shortcodes.length > 0);
  }

  if (sort === 'newest') {
    items.sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  } else if (sort === 'name') {
    items.sort((a, b) => a.name.localeCompare(b.name));
  } else {
    items.sort((a, b) => {
      if (a.featured !== b.featured) return a.featured ? -1 : 1;
      return b.installCount - a.installCount;
    });
  }

  return new Response(JSON.stringify({ items, total: items.length }), {
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'public, s-maxage=60, stale-while-revalidate=300',
    },
  });
};
