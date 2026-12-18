<script setup lang="ts">
import { computed, ref } from 'vue';
import {
  CATEGORY_OPTIONS,
  SOURCE_TYPE_LABELS,
  buildInstallDeepLink,
  type AddonItem,
} from '@/lib/types';

const props = defineProps<{
  initialAddons: AddonItem[];
}>();

const items = ref<AddonItem[]>(props.initialAddons);
const query = ref('');
const selectedCategory = ref('all');
const selectedType = ref('all');
const shortcodeOnly = ref(false);
const sortBy = ref<'popular' | 'newest' | 'name'>('popular');
const copiedKey = ref<string | null>(null);

const filtered = computed(() => {
  const q = query.value.trim().toLowerCase();
  const list = items.value.filter((item) => {
    if (selectedCategory.value !== 'all' && !item.categories.includes(selectedCategory.value)) {
      return false;
    }
    if (selectedType.value !== 'all' && item.sourceType !== selectedType.value) {
      return false;
    }
    if (shortcodeOnly.value && item.shortcodes.length === 0) {
      return false;
    }
    if (!q) return true;
    return (
      item.name.toLowerCase().includes(q) ||
      item.description.toLowerCase().includes(q) ||
      item.author.toLowerCase().includes(q) ||
      item.shortcodes.some((c) => c.toLowerCase().includes(q)) ||
      item.plugins.some((p) => p.name.toLowerCase().includes(q))
    );
  });

  return [...list].sort((a, b) => {
    if (sortBy.value === 'newest') return b.createdAt.localeCompare(a.createdAt);
    if (sortBy.value === 'name') return a.name.localeCompare(b.name);
    if (a.featured !== b.featured) return a.featured ? -1 : 1;
    return b.installCount - a.installCount;
  });
});

async function copyText(text: string, key: string) {
  try {
    await navigator.clipboard.writeText(text);
    copiedKey.value = key;
    setTimeout(() => {
      if (copiedKey.value === key) copiedKey.value = null;
    }, 1500);
  } catch {
    // ignore clipboard errors
  }
}

async function trackInstall(addon: AddonItem) {
  try {
    const res = await fetch(`/api/addons/${encodeURIComponent(addon.slug)}/install`, {
      method: 'POST',
    });
    if (res.ok) {
      const data = (await res.json()) as { installCount?: number };
      if (typeof data.installCount === 'number') {
        addon.installCount = data.installCount;
      }
    }
  } catch {
    // non-blocking
  }
}

function healthColor(status: AddonItem['healthStatus']): string {
  if (status === 'online') return 'var(--emerald)';
  if (status === 'degraded') return 'var(--amber)';
  if (status === 'offline') return 'var(--rose)';
  return 'var(--text-subtle)';
}

function healthLabel(status: AddonItem['healthStatus']): string {
  if (status === 'online') return 'Online';
  if (status === 'degraded') return 'Degraded';
  if (status === 'offline') return 'Offline';
  return 'Unchecked';
}
</script>

<template>
  <div class="space-y-6">
    <!-- Filter & Search Bar -->
    <div class="vessel-surface rounded-2xl p-4 sm:p-5">
      <div class="grid items-center gap-3 md:grid-cols-12">
        <div class="md:col-span-5">
          <input
            v-model="query"
            type="search"
            placeholder="Search addons, plugins, authors, or shortcodes..."
            class="h-10.5 w-full rounded-xl border px-3.5 text-sm outline-none transition-colors focus:border-[var(--accent)]"
            style="
              border-color: var(--border-strong);
              background-color: var(--bg-elevated);
              color: var(--text);
            "
          />
        </div>

        <div class="relative md:col-span-3">
          <select
            v-model="selectedType"
            class="vessel-select h-10.5 w-full cursor-pointer appearance-none rounded-xl border pr-9 pl-3.5 text-sm outline-none transition-colors focus:border-[var(--accent)]"
            style="
              border-color: var(--border-strong);
              background-color: var(--bg-elevated);
              color: var(--text);
            "
          >
            <option value="all">All Source Types</option>
            <option value="vessel_repo">Vessel Repositories</option>
            <option value="vessel_plugin">Single Vessel Plugins</option>
            <option value="stremio_v3">Stremio v3 Addons</option>
            <option value="nuvio">Nuvio Providers</option>
          </select>
          <svg
            class="pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2"
            style="color: var(--text-muted);"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </div>

        <div class="relative md:col-span-2">
          <select
            v-model="sortBy"
            class="vessel-select h-10.5 w-full cursor-pointer appearance-none rounded-xl border pr-9 pl-3.5 text-sm outline-none transition-colors focus:border-[var(--accent)]"
            style="
              border-color: var(--border-strong);
              background-color: var(--bg-elevated);
              color: var(--text);
            "
          >
            <option value="popular">Most Popular</option>
            <option value="newest">Newest</option>
            <option value="name">Name (A–Z)</option>
          </select>
          <svg
            class="pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2"
            style="color: var(--text-muted);"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </div>

        <label
          class="flex h-10.5 cursor-pointer items-center justify-center gap-2 rounded-xl border px-3 text-xs font-medium transition-colors md:col-span-2"
          :style="
            shortcodeOnly
              ? 'border-color: var(--accent); background-color: var(--accent-soft); color: var(--accent);'
              : 'border-color: var(--border-strong); background-color: var(--bg-elevated); color: var(--text-muted);'
          "
        >
          <input v-model="shortcodeOnly" type="checkbox" class="sr-only" />
          <span>Shortcodes Only</span>
        </label>
      </div>

      <!-- Category chips -->
      <div class="mt-3.5 flex flex-wrap items-center gap-1.5">
        <button
          type="button"
          class="rounded-full px-3 py-1 text-xs font-medium transition-colors"
          :style="
            selectedCategory === 'all'
              ? 'background-color: var(--accent); color: var(--accent-fg);'
              : 'background-color: var(--bg-elevated); color: var(--text-muted); border: 1px solid var(--border);'
          "
          @click="selectedCategory = 'all'"
        >
          All
        </button>
        <button
          v-for="cat in CATEGORY_OPTIONS"
          :key="cat.id"
          type="button"
          class="rounded-full px-3 py-1 text-xs font-medium transition-colors"
          :style="
            selectedCategory === cat.id
              ? 'background-color: var(--accent); color: var(--accent-fg);'
              : 'background-color: var(--bg-elevated); color: var(--text-muted); border: 1px solid var(--border);'
          "
          @click="selectedCategory = cat.id"
        >
          {{ cat.label }}
        </button>
      </div>
    </div>

    <!-- Results Count -->
    <div class="flex items-center justify-between text-xs" style="color: var(--text-muted);">
      <span>
        Showing <strong style="color: var(--text);">{{ filtered.length }}</strong> of
        {{ items.length }} verified sources
      </span>
      <a href="/submit" class="font-medium hover:underline" style="color: var(--accent);">
        + Submit an Addon or Shortcode
      </a>
    </div>

    <!-- Empty state -->
    <div
      v-if="filtered.length === 0"
      class="vessel-surface rounded-2xl p-10 text-center"
    >
      <p class="text-sm font-medium">No addons matched your filters.</p>
      <p class="mt-1 text-xs" style="color: var(--text-muted);">
        Try clearing your search query or switching category filters.
      </p>
    </div>

    <!-- Addon Cards Grid -->
    <div v-else class="grid gap-4 md:grid-cols-2">
      <article
        v-for="addon in filtered"
        :key="addon.id"
        class="vessel-surface vessel-surface-hover flex min-w-0 flex-col justify-between overflow-hidden rounded-2xl p-5"
      >
        <div class="min-w-0">
          <div class="flex min-w-0 items-start justify-between gap-3">
            <div class="flex min-w-0 flex-1 items-start gap-3">
              <img
                v-if="addon.iconUrl"
                :src="addon.iconUrl"
                :alt="addon.name"
                class="h-11 w-11 shrink-0 rounded-xl border object-cover"
                style="border-color: var(--border); background-color: var(--bg-elevated);"
                loading="lazy"
              />
              <div
                v-else
                class="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border text-base font-bold"
                style="
                  border-color: var(--border);
                  background-color: var(--accent-soft);
                  color: var(--accent);
                "
              >
                {{ addon.name.slice(0, 2).toUpperCase() }}
              </div>

              <div class="min-w-0">
                <div class="flex flex-wrap items-center gap-1.5">
                  <a
                    :href="`/addons/${addon.slug}`"
                    class="truncate text-base font-bold hover:underline"
                  >
                    {{ addon.name }}
                  </a>
                  <span
                    v-if="addon.trustBadge === 'official'"
                    class="rounded-full px-2 py-0.5 text-[10px] font-semibold uppercase"
                    style="background-color: var(--accent-soft); color: var(--accent);"
                  >
                    Official
                  </span>
                </div>

                <div class="mt-0.5 flex flex-wrap items-center gap-2 text-xs" style="color: var(--text-subtle);">
                  <span>{{ SOURCE_TYPE_LABELS[addon.sourceType] }}</span>
                  <span>·</span>
                  <span>{{ addon.pluginCount }} {{ addon.pluginCount === 1 ? 'plugin' : 'plugins' }}</span>
                  <span>·</span>
                  <span>by {{ addon.author }}</span>
                </div>
              </div>
            </div>

            <!-- Health Badge -->
            <span
              class="inline-flex shrink-0 items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-medium"
              style="border-color: var(--border);"
              :title="addon.lastCheckedAt ? `Last checked: ${addon.lastCheckedAt}` : 'Not checked yet'"
            >
              <span
                class="inline-block h-1.5 w-1.5 rounded-full"
                :style="`background-color: ${healthColor(addon.healthStatus)}`"
              />
              {{ healthLabel(addon.healthStatus) }}
            </span>
          </div>

          <p class="mt-3 line-clamp-2 break-words text-sm leading-relaxed" style="color: var(--text-muted);">
            {{ addon.description || 'Verified community source for Vessel.' }}
          </p>

          <!-- Categories & Languages -->
          <div class="mt-3 flex flex-wrap items-center gap-1.5">
            <span
              v-for="cat in addon.categories"
              :key="cat"
              class="rounded-md border px-2 py-0.5 text-[11px] capitalize"
              style="border-color: var(--border); color: var(--text-muted);"
            >
              {{ cat }}
            </span>
            <span
              v-for="lang in addon.languages.slice(0, 3)"
              :key="lang"
              class="rounded-md px-1.5 py-0.5 font-mono text-[10px] uppercase"
              style="background-color: var(--bg-elevated); color: var(--text-subtle);"
            >
              {{ lang }}
            </span>
          </div>

          <!-- Shortcodes -->
          <div v-if="addon.shortcodes.length > 0" class="mt-3 flex flex-wrap items-center gap-1.5">
            <span class="text-xs" style="color: var(--text-subtle);">Shortcode:</span>
            <button
              v-for="code in addon.shortcodes"
              :key="code"
              type="button"
              class="inline-flex items-center gap-1 rounded-md px-2 py-0.5 font-mono text-xs font-semibold transition-opacity hover:opacity-85"
              style="background-color: var(--accent-soft); color: var(--accent);"
              @click="copyText(code, `code-${addon.id}-${code}`)"
            >
              <span>{{ code }}</span>
              <span class="text-[10px] opacity-75">
                {{ copiedKey === `code-${addon.id}-${code}` ? '✓' : '⧉' }}
              </span>
            </button>
          </div>
        </div>

        <!-- Footer actions -->
        <div
          class="mt-4 flex flex-wrap items-center justify-between gap-2 border-t pt-3.5"
          style="border-color: var(--border);"
        >
          <span class="text-xs" style="color: var(--text-subtle);">
            {{ addon.installCount.toLocaleString() }} installs
          </span>

          <div class="flex flex-wrap items-center gap-2">
            <button
              type="button"
              class="vessel-btn-secondary rounded-lg px-2.5 py-1.5 text-xs"
              @click="copyText(addon.sourceUrl, `url-${addon.id}`)"
            >
              {{ copiedKey === `url-${addon.id}` ? 'URL Copied!' : 'Copy URL' }}
            </button>
            <a
              :href="`/addons/${addon.slug}`"
              class="vessel-btn-secondary rounded-lg px-2.5 py-1.5 text-xs"
            >
              Details
            </a>
            <a
              :href="buildInstallDeepLink(addon.sourceUrl, addon.shortcodes[0])"
              class="vessel-btn-primary rounded-lg px-3 py-1.5 text-xs"
              @click="trackInstall(addon)"
            >
              Install in Vessel
            </a>
          </div>
        </div>
      </article>
    </div>
  </div>
</template>
