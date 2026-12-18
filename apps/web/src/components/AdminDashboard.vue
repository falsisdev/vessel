<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { SOURCE_TYPE_LABELS, type AddonItem } from '@/lib/types';

interface AdminSubmission {
  id: number;
  requestType: string;
  name: string;
  sourceUrl: string;
  requestedShortcode: string | null;
  sourceType: string;
  description: string;
  authorName: string;
  contact: string | null;
  notes: string | null;
  status: 'pending' | 'approved' | 'rejected';
  reviewNote: string | null;
  createdAt: string;
}

const props = defineProps<{
  adminLogin: string;
  adminAvatar: string;
}>();

const loading = ref(true);
const addonsList = ref<AddonItem[]>([]);
const submissionsList = ref<AdminSubmission[]>([]);
const activeTab = ref<'pending' | 'addons' | 'history'>('pending');
const statusBanner = ref('');
const busyId = ref<number | null>(null);
const runningHealth = ref(false);
const syncingGist = ref(false);

const reviewShortcodes = reactive<Record<number, string>>({});
const reviewBadges = reactive<Record<number, 'official' | 'community'>>({});
const reviewNotes = reactive<Record<number, string>>({});
const addonShortcodeDrafts = reactive<Record<number, string>>({});

const pendingSubmissions = computed(() =>
  submissionsList.value.filter((s) => s.status === 'pending')
);
const historySubmissions = computed(() =>
  submissionsList.value.filter((s) => s.status !== 'pending')
);

async function loadOverview() {
  loading.value = true;
  try {
    const res = await fetch('/api/admin/overview');
    if (!res.ok) return;
    const data = (await res.json()) as {
      addons: AddonItem[];
      submissions: AdminSubmission[];
    };
    addonsList.value = data.addons;
    submissionsList.value = data.submissions;
    for (const s of data.submissions) {
      if (reviewShortcodes[s.id] === undefined) {
        reviewShortcodes[s.id] = s.requestedShortcode || '';
      }
      if (!reviewBadges[s.id]) {
        reviewBadges[s.id] = 'community';
      }
    }
    for (const a of data.addons) {
      addonShortcodeDrafts[a.id] = a.shortcodes.join(', ');
    }
  } finally {
    loading.value = false;
  }
}

async function reviewSubmission(id: number, decision: 'approve' | 'reject') {
  busyId.value = id;
  statusBanner.value = '';
  try {
    const res = await fetch(`/api/admin/submissions/${id}/review`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        decision,
        approvedShortcode: reviewShortcodes[id] || undefined,
        trustBadge: reviewBadges[id] || 'community',
        reviewNote: reviewNotes[id] || undefined,
      }),
    });
    const data = (await res.json()) as {
      ok?: boolean;
      error?: string;
      gistSync?: { ok: boolean; error?: string; count: number } | null;
    };
    if (!res.ok || !data.ok) {
      statusBanner.value = `Error: ${data.error || 'Action failed'}`;
      return;
    }
    if (decision === 'approve' && data.gistSync) {
      statusBanner.value = data.gistSync.ok
        ? `Approved! Live GitHub Gist synced (${data.gistSync.count} shortcodes).`
        : `Approved in DB, but Gist sync warning: ${data.gistSync.error}`;
    } else {
      statusBanner.value = `Submission #${id} marked as ${decision}.`;
    }
    await loadOverview();
  } finally {
    busyId.value = null;
  }
}

async function saveAddonShortcodes(addon: AddonItem) {
  busyId.value = addon.id;
  statusBanner.value = '';
  try {
    const codes = (addonShortcodeDrafts[addon.id] || '')
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    const res = await fetch(`/api/admin/addons/${addon.id}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ shortcodes: codes }),
    });
    const data = (await res.json()) as { ok?: boolean; gistSync?: { ok: boolean; count: number } };
    if (res.ok && data.ok) {
      statusBanner.value = `Updated shortcodes for ${addon.name} & synced Gist (${data.gistSync?.count ?? 0} codes).`;
      await loadOverview();
    }
  } finally {
    busyId.value = null;
  }
}

async function toggleTrustBadge(addon: AddonItem) {
  busyId.value = addon.id;
  const next = addon.trustBadge === 'official' ? 'community' : 'official';
  await fetch(`/api/admin/addons/${addon.id}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ trustBadge: next, featured: next === 'official' }),
  });
  await loadOverview();
  busyId.value = null;
}

async function deleteAddon(addon: AddonItem) {
  if (!confirm(`Remove "${addon.name}" from the directory and Gist?`)) return;
  busyId.value = addon.id;
  await fetch(`/api/admin/addons/${addon.id}`, { method: 'DELETE' });
  statusBanner.value = `Removed ${addon.name} and re-synced Gist.`;
  await loadOverview();
  busyId.value = null;
}

async function runHealthCheck() {
  runningHealth.value = true;
  statusBanner.value = '';
  try {
    const res = await fetch('/api/admin/health', { method: 'POST' });
    const data = (await res.json()) as { ok?: boolean; checked?: number };
    if (res.ok && data.ok) {
      statusBanner.value = `Health check completed for ${data.checked} sources.`;
      await loadOverview();
    }
  } finally {
    runningHealth.value = false;
  }
}

async function syncGistNow() {
  syncingGist.value = true;
  statusBanner.value = '';
  try {
    const res = await fetch('/api/admin/gist-sync', { method: 'POST' });
    const data = (await res.json()) as { ok?: boolean; count?: number; error?: string };
    statusBanner.value = data.ok
      ? `Official Gist synced (${data.count} shortcodes).`
      : `Gist sync error: ${data.error}`;
  } finally {
    syncingGist.value = false;
  }
}

async function logout() {
  await fetch('/api/auth/logout', { method: 'POST' });
  window.location.href = '/admin';
}

onMounted(() => {
  loadOverview();
});
</script>

<template>
  <div class="space-y-6">
    <!-- Top Controls Bar -->
    <div class="vessel-surface flex flex-wrap items-center justify-between gap-4 rounded-2xl p-4">
      <div class="flex items-center gap-3">
        <img
          v-if="props.adminAvatar"
          :src="props.adminAvatar"
          :alt="props.adminLogin"
          class="h-9 w-9 rounded-full border"
          style="border-color: var(--border);"
        />
        <div>
          <div class="text-sm font-bold">@{{ props.adminLogin }}</div>
          <div class="text-xs" style="color: var(--text-muted);">Maintainer Session</div>
        </div>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <button
          type="button"
          :disabled="runningHealth"
          class="vessel-btn-secondary rounded-xl px-3.5 py-2 text-xs disabled:opacity-50"
          @click="runHealthCheck"
        >
          {{ runningHealth ? 'Checking Health...' : 'Run Health Check' }}
        </button>
        <button
          type="button"
          :disabled="syncingGist"
          class="vessel-btn-secondary rounded-xl px-3.5 py-2 text-xs disabled:opacity-50"
          @click="syncGistNow"
        >
          {{ syncingGist ? 'Syncing Gist...' : 'Sync Gist Now' }}
        </button>
        <button
          type="button"
          class="rounded-xl border px-3.5 py-2 text-xs font-medium"
          style="border-color: var(--rose); color: var(--rose);"
          @click="logout"
        >
          Sign Out
        </button>
      </div>
    </div>

    <div
      v-if="statusBanner"
      class="rounded-xl border px-4 py-3 text-sm"
      style="border-color: var(--accent); background-color: var(--accent-soft); color: var(--text);"
    >
      {{ statusBanner }}
    </div>

    <!-- Tabs -->
    <div class="flex flex-wrap gap-2">
      <button
        type="button"
        class="rounded-xl px-4 py-2 text-xs font-semibold"
        :style="
          activeTab === 'pending'
            ? 'background-color: var(--accent); color: var(--accent-fg);'
            : 'background-color: var(--bg-card); color: var(--text-muted); border: 1px solid var(--border);'
        "
        @click="activeTab = 'pending'"
      >
        Pending Requests ({{ pendingSubmissions.length }})
      </button>
      <button
        type="button"
        class="rounded-xl px-4 py-2 text-xs font-semibold"
        :style="
          activeTab === 'addons'
            ? 'background-color: var(--accent); color: var(--accent-fg);'
            : 'background-color: var(--bg-card); color: var(--text-muted); border: 1px solid var(--border);'
        "
        @click="activeTab = 'addons'"
      >
        Published Addons ({{ addonsList.length }})
      </button>
      <button
        type="button"
        class="rounded-xl px-4 py-2 text-xs font-semibold"
        :style="
          activeTab === 'history'
            ? 'background-color: var(--accent); color: var(--accent-fg);'
            : 'background-color: var(--bg-card); color: var(--text-muted); border: 1px solid var(--border);'
        "
        @click="activeTab = 'history'"
      >
        Review History ({{ historySubmissions.length }})
      </button>
    </div>

    <div v-if="loading" class="vessel-surface rounded-2xl p-8 text-center text-sm" style="color: var(--text-muted);">
      Loading dashboard data...
    </div>

    <!-- Pending Submissions -->
    <div v-else-if="activeTab === 'pending'" class="space-y-4">
      <div
        v-if="pendingSubmissions.length === 0"
        class="vessel-surface rounded-2xl p-8 text-center text-sm"
        style="color: var(--text-muted);"
      >
        No pending submissions right now.
      </div>

      <div
        v-for="sub in pendingSubmissions"
        :key="sub.id"
        class="vessel-surface space-y-4 rounded-2xl p-5"
      >
        <div class="flex flex-wrap items-start justify-between gap-2">
          <div>
            <div class="flex flex-wrap items-center gap-2">
              <h3 class="text-base font-bold">{{ sub.name }}</h3>
              <span
                class="rounded-full px-2 py-0.5 text-[11px] font-semibold uppercase"
                style="background-color: var(--accent-soft); color: var(--accent);"
              >
                {{ sub.requestType }}
              </span>
              <span class="text-xs" style="color: var(--text-subtle);">
                by {{ sub.authorName }}
              </span>
            </div>
            <code class="mt-1 block break-all text-xs" style="color: var(--cyan);">
              {{ sub.sourceUrl }}
            </code>
          </div>
          <span class="text-xs" style="color: var(--text-subtle);">{{ sub.createdAt }}</span>
        </div>

        <p v-if="sub.description" class="text-sm" style="color: var(--text-muted);">
          {{ sub.description }}
        </p>
        <p v-if="sub.notes" class="text-xs italic" style="color: var(--text-subtle);">
          Note: {{ sub.notes }}
        </p>

        <div class="grid gap-3 sm:grid-cols-3">
          <div>
            <label class="block text-[11px] uppercase" style="color: var(--text-subtle);">
              Approve Shortcode (optional)
            </label>
            <input
              v-model="reviewShortcodes[sub.id]"
              type="text"
              placeholder="none"
              class="mt-1 w-full rounded-lg border px-2.5 py-1.5 font-mono text-xs"
              style="
                border-color: var(--border-strong);
                background-color: var(--bg-elevated);
                color: var(--text);
              "
            />
          </div>
          <div>
            <label class="block text-[11px] uppercase" style="color: var(--text-subtle);">
              Trust Badge
            </label>
            <select
              v-model="reviewBadges[sub.id]"
              class="mt-1 w-full rounded-lg border px-2.5 py-1.5 text-xs"
              style="
                border-color: var(--border-strong);
                background-color: var(--bg-elevated);
                color: var(--text);
              "
            >
              <option value="community">Community</option>
              <option value="official">Official</option>
            </select>
          </div>
          <div>
            <label class="block text-[11px] uppercase" style="color: var(--text-subtle);">
              Review Note
            </label>
            <input
              v-model="reviewNotes[sub.id]"
              type="text"
              placeholder="Optional note"
              class="mt-1 w-full rounded-lg border px-2.5 py-1.5 text-xs"
              style="
                border-color: var(--border-strong);
                background-color: var(--bg-elevated);
                color: var(--text);
              "
            />
          </div>
        </div>

        <div class="flex flex-wrap justify-end gap-2">
          <button
            type="button"
            :disabled="busyId === sub.id"
            class="rounded-lg border px-3.5 py-1.5 text-xs font-semibold"
            style="border-color: var(--rose); color: var(--rose);"
            @click="reviewSubmission(sub.id, 'reject')"
          >
            Reject
          </button>
          <button
            type="button"
            :disabled="busyId === sub.id"
            class="vessel-btn-primary rounded-lg px-4 py-1.5 text-xs"
            @click="reviewSubmission(sub.id, 'approve')"
          >
            Approve &amp; Publish
          </button>
        </div>
      </div>
    </div>

    <!-- Published Addons -->
    <div v-else-if="activeTab === 'addons'" class="space-y-3">
      <div
        v-for="addon in addonsList"
        :key="addon.id"
        class="vessel-surface flex flex-col justify-between gap-4 rounded-2xl p-4 sm:flex-row sm:items-center"
      >
        <div class="min-w-0 flex-1">
          <div class="flex flex-wrap items-center gap-2">
            <a :href="`/addons/${addon.slug}`" class="font-bold hover:underline">
              {{ addon.name }}
            </a>
            <span class="text-xs" style="color: var(--text-subtle);">
              {{ SOURCE_TYPE_LABELS[addon.sourceType] }} · {{ addon.pluginCount }} plugins ·
              {{ addon.installCount }} installs
            </span>
            <span class="rounded px-1.5 py-0.5 text-[10px] uppercase" style="background-color: var(--bg-elevated);">
              {{ addon.healthStatus }}
            </span>
          </div>
          <code class="mt-1 block truncate text-xs" style="color: var(--text-muted);">
            {{ addon.sourceUrl }}
          </code>
        </div>

        <div class="flex flex-wrap items-center gap-2">
          <input
            v-model="addonShortcodeDrafts[addon.id]"
            type="text"
            placeholder="codes: a, b"
            class="w-36 rounded-lg border px-2.5 py-1.5 font-mono text-xs"
            style="
              border-color: var(--border-strong);
              background-color: var(--bg-elevated);
              color: var(--text);
            "
          />
          <button
            type="button"
            :disabled="busyId === addon.id"
            class="vessel-btn-secondary rounded-lg px-2.5 py-1.5 text-xs"
            @click="saveAddonShortcodes(addon)"
          >
            Save Codes
          </button>
          <button
            type="button"
            :disabled="busyId === addon.id"
            class="vessel-btn-secondary rounded-lg px-2.5 py-1.5 text-xs capitalize"
            @click="toggleTrustBadge(addon)"
          >
            {{ addon.trustBadge }}
          </button>
          <button
            type="button"
            :disabled="busyId === addon.id"
            class="rounded-lg border px-2.5 py-1.5 text-xs"
            style="border-color: var(--rose); color: var(--rose);"
            @click="deleteAddon(addon)"
          >
            Delete
          </button>
        </div>
      </div>
    </div>

    <!-- History -->
    <div v-else class="space-y-3">
      <div
        v-if="historySubmissions.length === 0"
        class="vessel-surface rounded-2xl p-8 text-center text-sm"
        style="color: var(--text-muted);"
      >
        No reviewed submissions yet.
      </div>
      <div
        v-for="sub in historySubmissions"
        :key="sub.id"
        class="vessel-surface flex flex-wrap items-center justify-between gap-2 rounded-xl p-4 text-xs"
      >
        <div>
          <strong>{{ sub.name }}</strong>
          <span class="ml-2 font-mono" style="color: var(--text-muted);">{{ sub.sourceUrl }}</span>
          <span v-if="sub.reviewNote" class="ml-2 italic" style="color: var(--text-subtle);">
            — {{ sub.reviewNote }}
          </span>
        </div>
        <span
          class="rounded-full px-2.5 py-0.5 font-semibold uppercase"
          :style="
            sub.status === 'approved'
              ? 'background-color: rgba(166, 227, 161, 0.16); color: var(--emerald);'
              : 'background-color: rgba(243, 139, 168, 0.16); color: var(--rose);'
          "
        >
          {{ sub.status }}
        </span>
      </div>
    </div>
  </div>
</template>
