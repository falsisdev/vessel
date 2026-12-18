import { sql } from 'drizzle-orm';
import { integer, sqliteTable, text } from 'drizzle-orm/sqlite-core';

export const addons = sqliteTable('addons', {
  id: integer('id').primaryKey({ autoIncrement: true }),
  slug: text('slug').notNull().unique(),
  name: text('name').notNull(),
  description: text('description').notNull().default(''),
  sourceUrl: text('source_url').notNull().unique(),
  sourceType: text('source_type').notNull().default('vessel_repo'), // vessel_repo | vessel_plugin | stremio_v3 | nuvio
  shortcodesJson: text('shortcodes_json').notNull().default('[]'),
  trustBadge: text('trust_badge').notNull().default('community'), // official | community
  categoriesJson: text('categories_json').notNull().default('[]'),
  languagesJson: text('languages_json').notNull().default('["en"]'),
  iconUrl: text('icon_url'),
  author: text('author').notNull().default('Community'),
  websiteUrl: text('website_url'),
  pluginCount: integer('plugin_count').notNull().default(1),
  pluginsSnapshotJson: text('plugins_snapshot_json').notNull().default('[]'),
  domainsJson: text('domains_json').notNull().default('[]'),
  installCount: integer('install_count').notNull().default(0),
  healthStatus: text('health_status').notNull().default('unknown'), // online | degraded | offline | unknown
  lastCheckedAt: text('last_checked_at'),
  lastHttpStatus: integer('last_http_status'),
  featured: integer('featured').notNull().default(0),
  createdAt: text('created_at')
    .notNull()
    .default(sql`(datetime('now'))`),
  updatedAt: text('updated_at')
    .notNull()
    .default(sql`(datetime('now'))`),
});

export const submissions = sqliteTable('submissions', {
  id: integer('id').primaryKey({ autoIncrement: true }),
  requestType: text('request_type').notNull().default('addon'), // addon | shortcode | both
  name: text('name').notNull(),
  sourceUrl: text('source_url').notNull(),
  requestedShortcode: text('requested_shortcode'),
  sourceType: text('source_type').notNull().default('vessel_repo'),
  description: text('description').notNull().default(''),
  categoriesJson: text('categories_json').notNull().default('[]'),
  languagesJson: text('languages_json').notNull().default('["en"]'),
  authorName: text('author_name').notNull().default('Community'),
  contact: text('contact'),
  notes: text('notes'),
  validationSnapshotJson: text('validation_snapshot_json').notNull().default('{}'),
  status: text('status').notNull().default('pending'), // pending | approved | rejected
  reviewNote: text('review_note'),
  reviewedAt: text('reviewed_at'),
  createdAt: text('created_at')
    .notNull()
    .default(sql`(datetime('now'))`),
});

export const healthChecks = sqliteTable('health_checks', {
  id: integer('id').primaryKey({ autoIncrement: true }),
  addonId: integer('addon_id')
    .notNull()
    .references(() => addons.id, { onDelete: 'cascade' }),
  status: text('status').notNull(), // online | degraded | offline
  httpStatus: integer('http_status'),
  latencyMs: integer('latency_ms'),
  pluginCount: integer('plugin_count'),
  errorMessage: text('error_message'),
  checkedAt: text('checked_at')
    .notNull()
    .default(sql`(datetime('now'))`),
});

export type AddonRow = typeof addons.$inferSelect;
export type NewAddonRow = typeof addons.$inferInsert;
export type SubmissionRow = typeof submissions.$inferSelect;
export type HealthCheckRow = typeof healthChecks.$inferSelect;
