import { createHmac, timingSafeEqual } from 'node:crypto';
import type { AstroCookies } from 'astro';
import { env } from './env';

export const ADMIN_COOKIE_NAME = 'vessel_admin_session';
export const OAUTH_STATE_COOKIE = 'vessel_oauth_state';
const SESSION_TTL_SECONDS = 60 * 60 * 24 * 7; // 7 days

export interface AdminSession {
  login: string;
  avatarUrl: string;
  exp: number;
}

function signPayload(payloadB64: string): string {
  return createHmac('sha256', env.sessionSecret).update(payloadB64).digest('base64url');
}

export function encodeAdminSession(session: Omit<AdminSession, 'exp'>): string {
  const full: AdminSession = {
    ...session,
    exp: Math.floor(Date.now() / 1000) + SESSION_TTL_SECONDS,
  };
  const payloadB64 = Buffer.from(JSON.stringify(full), 'utf8').toString('base64url');
  const sig = signPayload(payloadB64);
  return `${payloadB64}.${sig}`;
}

export function verifyAdminSession(token: string | undefined): AdminSession | null {
  if (!token || !token.includes('.')) return null;
  const [payloadB64, sig] = token.split('.');
  if (!payloadB64 || !sig) return null;

  const expected = signPayload(payloadB64);
  const sigBuf = Buffer.from(sig);
  const expBuf = Buffer.from(expected);
  if (sigBuf.length !== expBuf.length || !timingSafeEqual(sigBuf, expBuf)) {
    return null;
  }

  try {
    const parsed = JSON.parse(Buffer.from(payloadB64, 'base64url').toString('utf8')) as AdminSession;
    if (!parsed.login || typeof parsed.exp !== 'number') return null;
    if (parsed.exp < Math.floor(Date.now() / 1000)) return null;
    if (parsed.login.toLowerCase() !== env.adminGithubLogin) return null;
    return parsed;
  } catch {
    return null;
  }
}

export function getAdminFromCookies(cookies: AstroCookies): AdminSession | null {
  return verifyAdminSession(cookies.get(ADMIN_COOKIE_NAME)?.value);
}

export function setAdminCookie(cookies: AstroCookies, session: Omit<AdminSession, 'exp'>) {
  const token = encodeAdminSession(session);
  const isProd = env.siteUrl.startsWith('https://');
  cookies.set(ADMIN_COOKIE_NAME, token, {
    path: '/',
    httpOnly: true,
    sameSite: 'lax',
    secure: isProd,
    maxAge: SESSION_TTL_SECONDS,
  });
}

export function clearAdminCookie(cookies: AstroCookies) {
  cookies.delete(ADMIN_COOKIE_NAME, { path: '/' });
}

export function resolvePublicOrigin(request: Request, url: URL): string {
  const forwardedHost = request.headers.get('x-forwarded-host')?.split(',')[0]?.trim();
  const host = forwardedHost || request.headers.get('host')?.split(',')[0]?.trim();

  if (host) {
    const isLocalHost = /^(localhost|127\.0\.0\.1|\[::1\])(?::\d+)?$/i.test(host);
    if (!isLocalHost || !process.env.VERCEL) {
      const forwardedProto = request.headers.get('x-forwarded-proto')?.split(',')[0]?.trim();
      const proto = forwardedProto || (isLocalHost ? 'http' : 'https');
      return `${proto}://${host}`.replace(/\/+$/, '');
    }
  }

  if (url.origin && !/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(?::\d+)?$/i.test(url.origin)) {
    return url.origin.replace(/\/+$/, '');
  }

  return env.siteUrl;
}
