import { randomBytes } from 'node:crypto';
import type { APIRoute } from 'astro';
import { OAUTH_STATE_COOKIE, resolvePublicOrigin } from '@/lib/auth';
import { env } from '@/lib/env';

export const GET: APIRoute = async ({ cookies, redirect, request, url }) => {
  if (!env.githubClientId) {
    return new Response('GITHUB_CLIENT_ID is not configured.', { status: 500 });
  }

  const state = randomBytes(20).toString('hex');
  const origin = resolvePublicOrigin(request, url);
  const callbackUrl = `${origin}/api/auth/github/callback`;

  cookies.set(OAUTH_STATE_COOKIE, state, {
    path: '/',
    httpOnly: true,
    sameSite: 'lax',
    secure: origin.startsWith('https://'),
    maxAge: 600,
  });

  const authUrl = new URL('https://github.com/login/oauth/authorize');
  authUrl.searchParams.set('client_id', env.githubClientId);
  authUrl.searchParams.set('redirect_uri', callbackUrl);
  authUrl.searchParams.set('scope', 'read:user');
  authUrl.searchParams.set('state', state);

  return redirect(authUrl.toString(), 302);
};
