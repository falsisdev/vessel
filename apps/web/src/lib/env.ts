export function getEnv(key: string, fallback = ''): string {
  const fromProcess = typeof process !== 'undefined' ? process.env?.[key] : undefined;
  if (fromProcess !== undefined && fromProcess !== '') return fromProcess;
  const metaEnv = (import.meta as unknown as { env?: Record<string, string | undefined> }).env;
  const fromMeta = metaEnv?.[key];
  if (fromMeta !== undefined && fromMeta !== '') return fromMeta;
  return fallback;
}

export const env = {
  get tursoUrl() {
    return getEnv('TURSO_DATABASE_URL', 'file:./local.db');
  },
  get tursoToken() {
    return getEnv('TURSO_AUTH_TOKEN');
  },
  get githubClientId() {
    return getEnv('GITHUB_CLIENT_ID');
  },
  get githubClientSecret() {
    return getEnv('GITHUB_CLIENT_SECRET');
  },
  get adminGithubLogin() {
    return getEnv('ADMIN_GITHUB_LOGIN', 'falsisdev').toLowerCase();
  },
  get githubGistToken() {
    return getEnv('GITHUB_GIST_TOKEN');
  },
  get gistId() {
    return getEnv('GIST_ID', 'd0926b19aef13683263c4a0ff5fea9e0');
  },
  get turnstileSiteKey() {
    return getEnv('PUBLIC_TURNSTILE_SITE_KEY');
  },
  get turnstileSecretKey() {
    return getEnv('TURNSTILE_SECRET_KEY');
  },
  get sessionSecret() {
    return getEnv('SESSION_SECRET', 'dev-insecure-session-secret');
  },
  get cronSecret() {
    return getEnv('CRON_SECRET');
  },
  get siteUrl() {
    return getEnv('PUBLIC_SITE_URL', 'https://vesselweb.vercel.app').replace(/\/+$/, '');
  },
};
