import { env } from './env';

export async function verifyTurnstileToken(token: string, remoteIp?: string): Promise<boolean> {
  const secret = env.turnstileSecretKey;
  if (!secret) {
    // Allow local dev when Turnstile is intentionally unconfigured
    return env.siteUrl.startsWith('http://localhost');
  }
  if (!token || token.length < 10) return false;

  const form = new URLSearchParams();
  form.set('secret', secret);
  form.set('response', token);
  if (remoteIp) form.set('remoteip', remoteIp);

  try {
    const res = await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify', {
      method: 'POST',
      body: form,
      signal: AbortSignal.timeout(8000),
    });
    if (!res.ok) return false;
    const data = (await res.json()) as { success?: boolean };
    return data.success === true;
  } catch {
    return false;
  }
}

const MAX_RATE_BUCKETS = 10_000;
const rateBuckets = new Map<string, { count: number; resetAt: number }>();

function pruneRateBuckets(now: number): void {
  if (rateBuckets.size < MAX_RATE_BUCKETS) return;
  for (const [k, v] of rateBuckets) {
    if (now > v.resetAt) {
      rateBuckets.delete(k);
    }
  }
  while (rateBuckets.size >= MAX_RATE_BUCKETS) {
    const oldestKey = rateBuckets.keys().next().value;
    if (oldestKey === undefined) break;
    rateBuckets.delete(oldestKey);
  }
}

export function checkRateLimit(key: string, maxRequests: number, windowMs: number): boolean {
  const now = Date.now();
  const current = rateBuckets.get(key);
  if (!current || now > current.resetAt) {
    pruneRateBuckets(now);
    rateBuckets.set(key, { count: 1, resetAt: now + windowMs });
    return true;
  }
  if (current.count >= maxRequests) {
    return false;
  }
  current.count += 1;
  return true;
}

export function getClientIp(request: Request): string {
  // Prefer edge/platform-set headers that clients cannot trivially spoof behind Cloudflare/reverse proxies.
  const cfIp = request.headers.get('cf-connecting-ip')?.trim();
  if (cfIp) return cfIp;
  const realIp = request.headers.get('x-real-ip')?.trim();
  if (realIp) return realIp;
  const forwarded = request.headers.get('x-forwarded-for');
  if (forwarded) {
    const parts = forwarded
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    // Use the rightmost entry added by the closest trusted proxy rather than client-supplied leftmost value.
    const last = parts[parts.length - 1];
    if (last) return last;
  }
  return 'unknown';
}
