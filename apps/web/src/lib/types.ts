import type { AddonRow } from './db/schema';

export type SourceType = 'vessel_repo' | 'vessel_plugin' | 'stremio_v3' | 'nuvio';
export type TrustBadge = 'official' | 'community';
export type HealthStatus = 'online' | 'degraded' | 'offline' | 'unknown';

export interface PluginSummary {
  id: string;
  name: string;
  version?: string;
  description?: string;
  contentTypes?: string[];
  domains?: string[];
  iconUrl?: string;
}

export interface AddonItem {
  id: number;
  slug: string;
  name: string;
  description: string;
  sourceUrl: string;
  sourceType: SourceType;
  shortcodes: string[];
  trustBadge: TrustBadge;
  categories: string[];
  languages: string[];
  iconUrl: string | null;
  author: string;
  websiteUrl: string | null;
  pluginCount: number;
  plugins: PluginSummary[];
  domains: string[];
  installCount: number;
  healthStatus: HealthStatus;
  lastCheckedAt: string | null;
  lastHttpStatus: number | null;
  featured: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ValidationResult {
  valid: boolean;
  resolvedUrl: string;
  sourceType: SourceType | null;
  name: string;
  description: string;
  author: string;
  iconUrl: string | null;
  websiteUrl: string | null;
  categories: string[];
  languages: string[];
  pluginCount: number;
  plugins: PluginSummary[];
  domains: string[];
  httpStatus: number | null;
  latencyMs: number;
  warnings: string[];
  errors: string[];
}

export function safeJsonParse<T>(raw: string | null | undefined, fallback: T): T {
  if (!raw) return fallback;
  try {
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

export function addonRowToItem(row: AddonRow): AddonItem {
  return {
    id: row.id,
    slug: row.slug,
    name: row.name,
    description: row.description,
    sourceUrl: row.sourceUrl,
    sourceType: (row.sourceType as SourceType) || 'vessel_repo',
    shortcodes: safeJsonParse<string[]>(row.shortcodesJson, []),
    trustBadge: row.trustBadge === 'official' ? 'official' : 'community',
    categories: safeJsonParse<string[]>(row.categoriesJson, []),
    languages: safeJsonParse<string[]>(row.languagesJson, ['en']),
    iconUrl: row.iconUrl ?? null,
    author: row.author,
    websiteUrl: row.websiteUrl ?? null,
    pluginCount: row.pluginCount,
    plugins: safeJsonParse<PluginSummary[]>(row.pluginsSnapshotJson, []),
    domains: safeJsonParse<string[]>(row.domainsJson, []),
    installCount: row.installCount,
    healthStatus: (row.healthStatus as HealthStatus) || 'unknown',
    lastCheckedAt: row.lastCheckedAt ?? null,
    lastHttpStatus: row.lastHttpStatus ?? null,
    featured: row.featured === 1,
    createdAt: row.createdAt,
    updatedAt: row.updatedAt,
  };
}

export function slugify(input: string): string {
  return input
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 64) || 'addon';
}

export function normalizeShortcode(code: string): string {
  return code.trim().toLowerCase().replace(/[^a-z0-9_-]/g, '');
}

export function isValidShortcode(code: string): boolean {
  return /^[a-z0-9][a-z0-9_-]{1,23}$/.test(code);
}

export function buildInstallDeepLink(sourceUrl: string, primaryShortcode?: string): string {
  const target = primaryShortcode || sourceUrl;
  return `vessel://install?src=${encodeURIComponent(target)}`;
}

export const SOURCE_TYPE_LABELS: Record<SourceType, string> = {
  vessel_repo: 'Vessel Repository',
  vessel_plugin: 'Vessel Plugin',
  stremio_v3: 'Stremio v3 Addon',
  nuvio: 'Nuvio Provider',
};

export const CATEGORY_OPTIONS = [
  { id: 'movie', label: 'Movies' },
  { id: 'series', label: 'TV Series' },
  { id: 'anime', label: 'Anime' },
  { id: 'live', label: 'Live TV' },
  { id: 'subtitles', label: 'Subtitles' },
  { id: 'debrid', label: 'Debrid / Torrent' },
  { id: 'metadata', label: 'Catalog & Meta' },
] as const;
