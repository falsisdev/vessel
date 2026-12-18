import type { APIRoute } from 'astro';
import { OAUTH_STATE_COOKIE, resolvePublicOrigin, setAdminCookie } from '@/lib/auth';
import { env } from '@/lib/env';

export const GET: APIRoute = async ({ cookies, redirect, request, url }) => {
  const code = url.searchParams.get('code');
  const state = url.searchParams.get('state');
  const expectedState = cookies.get(OAUTH_STATE_COOKIE)?.value;
  cookies.delete(OAUTH_STATE_COOKIE, { path: '/' });

  if (!code || !state || !expectedState || state !== expectedState) {
    return redirect('/admin?error=invalid_state', 302);
  }

  const origin = resolvePublicOrigin(request, url);
  const callbackUrl = `${origin}/api/auth/github/callback`;

  try {
    const tokenRes = await fetch('https://github.com/login/oauth/access_token', {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        client_id: env.githubClientId,
        client_secret: env.githubClientSecret,
        code,
        redirect_uri: callbackUrl,
      }),
      signal: AbortSignal.timeout(10000),
    });

    const tokenData = (await tokenRes.json()) as { access_token?: string };
    if (!tokenData.access_token) {
      return redirect('/admin?error=token_exchange_failed', 302);
    }

    const userRes = await fetch('https://api.github.com/user', {
      headers: {
        Authorization: `Bearer ${tokenData.access_token}`,
        Accept: 'application/vnd.github+json',
        'User-Agent': 'vessel-web/1.0',
      },
      signal: AbortSignal.timeout(10000),
    });

    if (!userRes.ok) {
      return redirect('/admin?error=user_fetch_failed', 302);
    }

    const user = (await userRes.json()) as { login?: string; avatar_url?: string };
    if (!user.login || user.login.toLowerCase() !== env.adminGithubLogin) {
      return redirect('/admin?error=unauthorized_account', 302);
    }

    setAdminCookie(cookies, {
      login: user.login,
      avatarUrl: user.avatar_url || '',
    });

    return redirect('/admin', 302);
  } catch {
    return redirect('/admin?error=oauth_error', 302);
  }
};
