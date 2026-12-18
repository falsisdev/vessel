import { env } from './env';

export type PlatformKey = 'macos' | 'windows' | 'linux' | 'android' | 'ios' | 'other';

export interface ReleaseAsset {
  name: string;
  downloadUrl: string;
  size: number;
  downloadCount: number;
  platform: PlatformKey;
  label: string;
  recommended: boolean;
}

export interface ReleaseInfo {
  id: number;
  tagName: string;
  name: string;
  body: string;
  htmlUrl: string;
  publishedAt: string;
  prerelease: boolean;
  assets: ReleaseAsset[];
}

interface RawGithubRelease {
  id: number;
  tag_name: string;
  name: string | null;
  body: string | null;
  html_url: string;
  published_at: string;
  prerelease: boolean;
  draft: boolean;
  assets: Array<{
    name: string;
    browser_download_url: string;
    size: number;
    download_count: number;
  }>;
}

const REPO = 'falsisdev/vessel';
const CACHE_TTL_MS = 5 * 60 * 1000;
let cachedReleases: { data: ReleaseInfo[]; expiresAt: number } | null = null;

function classifyAsset(name: string): { platform: PlatformKey; label: string; recommended: boolean } {
  const lower = name.toLowerCase();
  if (lower.endsWith('.ipa')) {
    return { platform: 'ios', label: 'iOS / iPadOS (.ipa — SideStore / AltStore)', recommended: true };
  }
  if (lower.endsWith('.apk')) {
    if (lower.includes('arm64')) {
      return { platform: 'android', label: 'Android ARM64-v8a (64-bit — Recommended)', recommended: true };
    }
    if (lower.includes('armeabi') || lower.includes('armv7')) {
      return { platform: 'android', label: 'Android ARMv7 (32-bit Legacy & Budget TV)', recommended: false };
    }
    if (lower.includes('x86_64') || lower.includes('x86')) {
      return { platform: 'android', label: 'Android x86_64 (Chromebooks & Emulators)', recommended: false };
    }
    if (lower.includes('universal')) {
      return { platform: 'android', label: 'Android Universal (All Architectures)', recommended: false };
    }
    return { platform: 'android', label: `Android (${name})`, recommended: false };
  }
  if (lower.endsWith('.dmg')) {
    if (lower.includes('macos_native') || lower.includes('swift')) {
      return { platform: 'macos', label: 'macOS Native SwiftUI Preview (Apple Silicon)', recommended: false };
    }
    if (lower.includes('aarch64') || lower.includes('arm64')) {
      return { platform: 'macos', label: 'macOS Apple Silicon (M1–M4 — Recommended)', recommended: true };
    }
    if (lower.includes('x64') || lower.includes('x86_64')) {
      return { platform: 'macos', label: 'macOS Intel (x64)', recommended: false };
    }
    return { platform: 'macos', label: `macOS (${name})`, recommended: false };
  }
  if (lower.endsWith('.exe')) {
    if (lower.includes('x64')) {
      return { platform: 'windows', label: 'Windows 64-bit x64 (Intel / AMD — Recommended)', recommended: true };
    }
    if (lower.includes('arm64')) {
      return { platform: 'windows', label: 'Windows 11 ARM64 (Snapdragon / Surface)', recommended: false };
    }
    if (lower.includes('x86')) {
      return { platform: 'windows', label: 'Windows 32-bit x86 (Legacy Systems)', recommended: false };
    }
    return { platform: 'windows', label: `Windows Installer (${name})`, recommended: false };
  }
  if (lower.endsWith('.msi')) {
    if (lower.includes('x64')) {
      return { platform: 'windows', label: 'Windows 64-bit MSI Package (.msi)', recommended: false };
    }
    if (lower.includes('arm64')) {
      return { platform: 'windows', label: 'Windows ARM64 MSI Package (.msi)', recommended: false };
    }
    return { platform: 'windows', label: `Windows MSI (${name})`, recommended: false };
  }
  if (lower.endsWith('.appimage')) {
    return { platform: 'linux', label: 'Linux Portable AppImage (x86_64 — Recommended)', recommended: true };
  }
  if (lower.endsWith('.deb')) {
    return { platform: 'linux', label: 'Debian / Ubuntu / Mint (.deb)', recommended: false };
  }
  if (lower.endsWith('.rpm')) {
    return { platform: 'linux', label: 'Fedora / RHEL / openSUSE (.rpm)', recommended: false };
  }
  if (lower.endsWith('.flatpak')) {
    return { platform: 'linux', label: 'Linux Flatpak Bundle (Steam Deck / Silverblue)', recommended: false };
  }
  return { platform: 'other', label: name, recommended: false };
}

export async function fetchReleases(limit = 20): Promise<ReleaseInfo[]> {
  if (cachedReleases && Date.now() < cachedReleases.expiresAt) {
    return cachedReleases.data.slice(0, limit);
  }

  const headers: Record<string, string> = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'vessel-web/1.0',
  };
  if (env.githubGistToken) {
    headers.Authorization = `Bearer ${env.githubGistToken}`;
  }

  try {
    const res = await fetch(`https://api.github.com/repos/${REPO}/releases?per_page=30`, {
      headers,
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) {
      return cachedReleases?.data.slice(0, limit) ?? [];
    }
    const raw = (await res.json()) as RawGithubRelease[];
    const parsed: ReleaseInfo[] = raw
      .filter((r) => !r.draft)
      .map((r) => ({
        id: r.id,
        tagName: r.tag_name,
        name: r.name || r.tag_name,
        body: r.body || '',
        htmlUrl: r.html_url,
        publishedAt: r.published_at,
        prerelease: r.prerelease,
        assets: r.assets
          .filter((a) => !a.name.endsWith('.sig') && !a.name.endsWith('.json') && !a.name.endsWith('.tar.gz'))
          .map((a) => {
            const meta = classifyAsset(a.name);
            return {
              name: a.name,
              downloadUrl: a.browser_download_url,
              size: a.size,
              downloadCount: a.download_count,
              ...meta,
            };
          }),
      }));

    cachedReleases = { data: parsed, expiresAt: Date.now() + CACHE_TTL_MS };
    return parsed.slice(0, limit);
  } catch {
    return cachedReleases?.data.slice(0, limit) ?? [];
  }
}

export async function fetchLatestRelease(): Promise<ReleaseInfo | null> {
  const releases = await fetchReleases(10);
  return releases.find((r) => !r.prerelease) ?? releases[0] ?? null;
}

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '—';
  const units = ['B', 'KB', 'MB', 'GB'];
  let idx = 0;
  let val = bytes;
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024;
    idx += 1;
  }
  return `${val.toFixed(val >= 10 || idx === 0 ? 0 : 1)} ${units[idx]}`;
}

export const ALTSTORE_SOURCE_URL =
  'https://raw.githubusercontent.com/falsisdev/vessel/main/altstore-source.json';
