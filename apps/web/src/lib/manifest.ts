import { lookup } from 'node:dns/promises';
import { isIP } from 'node:net';
import type { PluginSummary, ValidationResult } from './types';

function isForbiddenIpv4(ip: string): boolean {
  const parts = ip.split('.').map(Number);
  if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
    return true;
  }
  const [a, b] = parts as [number, number, number, number];
  if (a === 0 || a === 10 || a === 127 || a >= 224) return true;
  if (a === 169 && b === 254) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 192 && b === 168) return true;
  // CGNAT RFC 6598 (100.64.0.0/10)
  if (a === 100 && b >= 64 && b <= 127) return true;
  return false;
}

function isForbiddenIp(rawIp: string): boolean {
  const ip = rawIp.trim().toLowerCase().replace(/^\[|\]$/g, '');
  const version = isIP(ip);
  if (version === 4) {
    return isForbiddenIpv4(ip);
  }
  if (version === 6) {
    if (ip === '::' || ip === '::1') return true;
    // IPv4-mapped IPv6 (e.g. ::ffff:127.0.0.1 or hex ::ffff:7f00:1)
    if (ip.startsWith('::ffff:')) {
      const tail = ip.slice('::ffff:'.length);
      if (isIP(tail) === 4) {
        return isForbiddenIpv4(tail);
      }
      const hexParts = tail.split(':');
      if (hexParts.length === 2) {
        const hi = parseInt(hexParts[0] || '', 16);
        const lo = parseInt(hexParts[1] || '', 16);
        if (Number.isFinite(hi) && Number.isFinite(lo)) {
          const ipv4 = `${(hi >> 8) & 0xff}.${hi & 0xff}.${(lo >> 8) & 0xff}.${lo & 0xff}`;
          return isForbiddenIpv4(ipv4);
        }
      }
      return true;
    }
    if (ip.startsWith('fc') || ip.startsWith('fd') || ip.startsWith('fe80') || ip.startsWith('ff')) {
      return true;
    }
  }
  return false;
}

function isPrivateOrForbiddenHost(hostname: string): boolean {
  const lower = hostname.toLowerCase().replace(/^\[|\]$/g, '');
  if (
    lower === 'localhost' ||
    lower.endsWith('.localhost') ||
    lower.endsWith('.local') ||
    lower.endsWith('.internal') ||
    lower.endsWith('.home.arpa')
  ) {
    return true;
  }
  if (isIP(lower)) {
    return isForbiddenIp(lower);
  }
  return false;
}

async function resolvesToForbiddenIp(hostname: string): Promise<boolean> {
  if (isPrivateOrForbiddenHost(hostname)) return true;
  const lower = hostname.toLowerCase().replace(/^\[|\]$/g, '');
  if (isIP(lower)) return false;
  try {
    const records = await lookup(lower, { all: true, verbatim: true });
    if (records.length === 0) return true;
    return records.some((rec) => isForbiddenIp(rec.address));
  } catch {
    // Fail-closed when DNS cannot be resolved cleanly.
    return true;
  }
}

/**
 * Normalizes Vessel source shorthands (`gh:owner/repo`, `gl:owner/repo`, `stremio://`, `https://...`)
 * into candidate HTTPS URLs to probe.
 */
export function expandSourceInput(rawInput: string): {
  candidates: string[];
  canonicalSource: string;
  error?: string;
} {
  const trimmed = rawInput.trim();
  if (!trimmed) {
    return { candidates: [], canonicalSource: '', error: 'Source URL cannot be empty.' };
  }

  if (trimmed.startsWith('gh:')) {
    const rest = trimmed.slice(3).replace(/^\/+/, '');
    const parts = rest.split('/').filter(Boolean);
    if (parts.length < 2) {
      return { candidates: [], canonicalSource: trimmed, error: 'GitHub shorthand must be gh:owner/repo.' };
    }
    const [owner, repo, ...sub] = parts;
    const suffix = sub.length > 0 ? sub.join('/') : 'repo.json';
    return {
      canonicalSource: trimmed,
      candidates: [
        `https://raw.githubusercontent.com/${owner}/${repo}/main/${suffix}`,
        `https://raw.githubusercontent.com/${owner}/${repo}/master/${suffix}`,
      ],
    };
  }

  if (trimmed.startsWith('gl:')) {
    const rest = trimmed.slice(3).replace(/^\/+/, '');
    const parts = rest.split('/').filter(Boolean);
    if (parts.length < 2) {
      return { candidates: [], canonicalSource: trimmed, error: 'GitLab shorthand must be gl:owner/repo.' };
    }
    const [owner, repo, ...sub] = parts;
    const suffix = sub.length > 0 ? sub.join('/') : 'repo.json';
    return {
      canonicalSource: trimmed,
      candidates: [
        `https://gitlab.com/${owner}/${repo}/-/raw/main/${suffix}`,
        `https://gitlab.com/${owner}/${repo}/-/raw/master/${suffix}`,
      ],
    };
  }

  let normalized = trimmed;
  if (normalized.startsWith('stremio://')) {
    normalized = `https://${normalized.slice('stremio://'.length)}`;
  }

  let parsed: URL;
  try {
    parsed = new URL(normalized);
  } catch {
    return {
      candidates: [],
      canonicalSource: trimmed,
      error: 'Enter a valid https:// URL, stremio:// URL, or gh:owner/repo shorthand.',
    };
  }

  if (parsed.protocol !== 'https:') {
    return {
      candidates: [],
      canonicalSource: trimmed,
      error: 'Only HTTPS sources are allowed for security.',
    };
  }

  if (isPrivateOrForbiddenHost(parsed.hostname)) {
    return {
      candidates: [],
      canonicalSource: trimmed,
      error: 'Localhost and private network addresses are not permitted.',
    };
  }

  // Convert github.com/owner/repo into raw repo.json candidates
  if (parsed.hostname === 'github.com') {
    const segs = parsed.pathname.split('/').filter(Boolean);
    if (segs.length === 2) {
      return {
        canonicalSource: `gh:${segs[0]}/${segs[1]}`,
        candidates: [
          `https://raw.githubusercontent.com/${segs[0]}/${segs[1]}/main/repo.json`,
          `https://raw.githubusercontent.com/${segs[0]}/${segs[1]}/master/repo.json`,
        ],
      };
    }
  }

  return { candidates: [parsed.toString()], canonicalSource: parsed.toString() };
}

function mapContentTypesToCategories(types: string[]): string[] {
  const set = new Set<string>();
  for (const raw of types) {
    const t = raw.toLowerCase();
    if (t.includes('movie') || t.includes('film')) set.add('movie');
    if (t.includes('series') || t.includes('tv') || t.includes('show')) set.add('series');
    if (t.includes('anime')) set.add('anime');
    if (t.includes('live') || t.includes('iptv') || t.includes('channel')) set.add('live');
    if (t.includes('sub')) set.add('subtitles');
    if (t.includes('debrid') || t.includes('torrent')) set.add('debrid');
    if (t.includes('meta') || t.includes('catalog')) set.add('metadata');
  }
  return Array.from(set);
}

export async function validateAddonSource(rawInput: string): Promise<ValidationResult> {
  const started = Date.now();
  const base: ValidationResult = {
    valid: false,
    resolvedUrl: rawInput.trim(),
    sourceType: null,
    name: '',
    description: '',
    author: 'Community',
    iconUrl: null,
    websiteUrl: null,
    categories: [],
    languages: ['en'],
    pluginCount: 0,
    plugins: [],
    domains: [],
    httpStatus: null,
    latencyMs: 0,
    warnings: [],
    errors: [],
  };

  const expanded = expandSourceInput(rawInput);
  if (expanded.error || expanded.candidates.length === 0) {
    base.errors.push(expanded.error || 'Could not resolve source URL.');
    base.latencyMs = Date.now() - started;
    return base;
  }

  let res: Response | null = null;
  let fetchedUrl = expanded.candidates[0]!;
  let lastStatus: number | null = null;

  for (const candidate of expanded.candidates) {
    try {
      const parsedCandidate = new URL(candidate);
      if (parsedCandidate.protocol !== 'https:' || (await resolvesToForbiddenIp(parsedCandidate.hostname))) {
        base.warnings.push(`Blocked forbidden or unresolvable host for ${candidate}`);
        continue;
      }
      const attempt = await fetch(candidate, {
        headers: {
          Accept: 'application/json, text/plain;q=0.9, */*;q=0.5',
          'User-Agent': 'Vessel-Web-Validator/1.0',
        },
        redirect: 'manual',
        signal: AbortSignal.timeout(12000),
      });
      if (attempt.status >= 300 && attempt.status < 400) {
        const loc = attempt.headers.get('location');
        if (loc) {
          const nextUrl = new URL(loc, candidate);
          if (nextUrl.protocol !== 'https:' || (await resolvesToForbiddenIp(nextUrl.hostname))) {
            base.warnings.push(`Blocked unsafe redirect target from ${candidate}`);
            continue;
          }
          const redirected = await fetch(nextUrl.toString(), {
            headers: {
              Accept: 'application/json, text/plain;q=0.9, */*;q=0.5',
              'User-Agent': 'Vessel-Web-Validator/1.0',
            },
            redirect: 'manual',
            signal: AbortSignal.timeout(12000),
          });
          lastStatus = redirected.status;
          if (redirected.ok) {
            res = redirected;
            fetchedUrl = nextUrl.toString();
            break;
          }
        }
        continue;
      }
      lastStatus = attempt.status;
      if (attempt.ok) {
        res = attempt;
        fetchedUrl = attempt.url || candidate;
        break;
      }
    } catch (err) {
      base.warnings.push(`Probe failed for ${candidate}: ${err instanceof Error ? err.message : 'network error'}`);
    }
  }

  base.resolvedUrl = fetchedUrl;
  base.httpStatus = lastStatus;
  base.latencyMs = Date.now() - started;

  if (!res) {
    base.errors.push(
      lastStatus
        ? `Remote server returned HTTP ${lastStatus}. Make sure the URL points to a valid repo.json or manifest.json.`
        : 'Could not reach the source URL within 12 seconds.'
    );
    return base;
  }

  let data: Record<string, unknown>;
  try {
    const text = await res.text();
    if (text.length > 2 * 1024 * 1024) {
      base.errors.push('Manifest response exceeds 2 MB safety limit.');
      return base;
    }
    const parsed = JSON.parse(text);
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
      base.errors.push('Response JSON must be an object.');
      return base;
    }
    data = parsed as Record<string, unknown>;
  } catch {
    base.errors.push('Response is not valid JSON.');
    return base;
  }

  // 1. Vessel Repository (`repo.json` with `plugins: [...]`)
  if (Array.isArray(data.plugins)) {
    const pluginsRaw = data.plugins as Array<Record<string, unknown>>;
    const plugins: PluginSummary[] = pluginsRaw.slice(0, 100).map((p, idx) => ({
      id: String(p.id || `plugin-${idx + 1}`),
      name: String(p.name || p.id || `Plugin ${idx + 1}`),
      version: typeof p.version === 'string' ? p.version : undefined,
      description: typeof p.description === 'string' ? p.description : undefined,
      contentTypes: Array.isArray(p.contentTypes) ? p.contentTypes.map(String) : [],
      domains: Array.isArray(p.domains) ? p.domains.map(String) : [],
      iconUrl: typeof p.iconUrl === 'string' ? p.iconUrl : typeof p.icon === 'string' ? p.icon : undefined,
    }));

    const allTypes = plugins.flatMap((p) => p.contentTypes || []);
    const allDomains = Array.from(new Set(plugins.flatMap((p) => p.domains || []))).slice(0, 60);
    const langs = new Set<string>();
    for (const p of pluginsRaw) {
      if (typeof p.language === 'string' && p.language) langs.add(p.language.toLowerCase());
      if (Array.isArray(p.languages)) {
        for (const l of p.languages) langs.add(String(l).toLowerCase());
      }
    }

    base.valid = plugins.length > 0;
    base.sourceType = 'vessel_repo';
    base.name = String(data.name || data.title || 'Vessel Repository');
    base.description = String(data.description || '');
    base.author = String(data.author || data.maintainer || 'Community');
    base.iconUrl = typeof data.iconUrl === 'string' ? data.iconUrl : typeof data.icon === 'string' ? data.icon : null;
    base.websiteUrl = typeof data.website === 'string' ? data.website : typeof data.homepage === 'string' ? data.homepage : null;
    base.pluginCount = pluginsRaw.length;
    base.plugins = plugins;
    base.domains = allDomains;
    base.categories = mapContentTypesToCategories(allTypes);
    base.languages = langs.size > 0 ? Array.from(langs) : ['en'];

    if (plugins.length === 0) {
      base.errors.push('Repository contains 0 plugins.');
    }
    return base;
  }

  // 2. Stremio v3 Addon (`resources` + `id` + `version`)
  if (Array.isArray(data.resources) && typeof data.id === 'string' && typeof data.name === 'string') {
    const types = Array.isArray(data.types) ? data.types.map(String) : [];
    const resources = data.resources.map((r) => (typeof r === 'string' ? r : String((r as Record<string, unknown>)?.name || '')));
    const categories = mapContentTypesToCategories([...types, ...resources]);

    base.valid = true;
    base.sourceType = 'stremio_v3';
    base.name = String(data.name);
    base.description = String(data.description || '');
    base.author = typeof data.author === 'string' ? data.author : 'Stremio Community';
    base.iconUrl = typeof data.logo === 'string' ? data.logo : typeof data.icon === 'string' ? data.icon : null;
    base.websiteUrl = typeof data.contactEmail === 'string' ? null : typeof data.homepage === 'string' ? data.homepage : null;
    base.pluginCount = 1;
    base.plugins = [
      {
        id: String(data.id),
        name: String(data.name),
        version: typeof data.version === 'string' ? data.version : undefined,
        description: typeof data.description === 'string' ? data.description : undefined,
        contentTypes: types,
        iconUrl: base.iconUrl ?? undefined,
      },
    ];
    base.domains = [new URL(fetchedUrl).hostname];
    base.categories = categories.length > 0 ? categories : ['movie', 'series'];
    base.languages = ['en'];
    return base;
  }

  // 3. Nuvio Provider Manifest (`scrapers: [...]` or `providers: [...]`)
  if (Array.isArray(data.scrapers) || Array.isArray(data.providers)) {
    const list = ((data.scrapers || data.providers) as Array<Record<string, unknown>>) || [];
    const plugins: PluginSummary[] = list.slice(0, 100).map((s, idx) => ({
      id: String(s.id || `scraper-${idx + 1}`),
      name: String(s.name || s.id || `Scraper ${idx + 1}`),
      version: typeof s.version === 'string' ? s.version : undefined,
      description: typeof s.description === 'string' ? s.description : undefined,
      contentTypes: Array.isArray(s.supportedTypes) ? s.supportedTypes.map(String) : ['movie', 'series'],
    }));
    base.valid = plugins.length > 0;
    base.sourceType = 'nuvio';
    base.name = String(data.name || 'Nuvio Provider Bundle');
    base.description = String(data.description || 'Compatible Nuvio scraper repository.');
    base.author = String(data.author || 'Nuvio Community');
    base.iconUrl = typeof data.logo === 'string' ? data.logo : null;
    base.pluginCount = list.length;
    base.plugins = plugins;
    base.domains = [new URL(fetchedUrl).hostname];
    base.categories = mapContentTypesToCategories(plugins.flatMap((p) => p.contentTypes || []));
    base.languages = ['en'];
    return base;
  }

  // 4. Single Vessel Plugin (`manifest.json` with `id`, `name`, `entry`/`capabilities`/`domains`)
  if (typeof data.id === 'string' && typeof data.name === 'string' && (data.entry || data.capabilities || data.domains)) {
    const contentTypes = Array.isArray(data.contentTypes) ? data.contentTypes.map(String) : [];
    const domains = Array.isArray(data.domains) ? data.domains.map(String) : [];
    const capabilities = Array.isArray(data.capabilities) ? data.capabilities.map(String) : [];

    base.valid = true;
    base.sourceType = 'vessel_plugin';
    base.name = String(data.name);
    base.description = String(data.description || '');
    base.author = typeof data.author === 'string' ? data.author : 'Community';
    base.iconUrl = typeof data.iconUrl === 'string' ? data.iconUrl : typeof data.icon === 'string' ? data.icon : null;
    base.websiteUrl = typeof data.website === 'string' ? data.website : null;
    base.pluginCount = 1;
    base.plugins = [
      {
        id: String(data.id),
        name: String(data.name),
        version: typeof data.version === 'string' ? data.version : undefined,
        description: typeof data.description === 'string' ? data.description : undefined,
        contentTypes,
        domains,
        iconUrl: base.iconUrl ?? undefined,
      },
    ];
    base.domains = domains;
    base.categories = mapContentTypesToCategories([...contentTypes, ...capabilities]);
    base.languages = typeof data.language === 'string' ? [data.language.toLowerCase()] : ['en'];
    return base;
  }

  base.errors.push(
    'Unrecognized manifest format. Expected a Vessel repo.json, Vessel manifest.json, Stremio v3 manifest.json, or Nuvio provider manifest.'
  );
  return base;
}
