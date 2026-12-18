<script setup lang="ts">
import { ref } from 'vue';
import { SOURCE_TYPE_LABELS, buildInstallDeepLink, type ValidationResult } from '@/lib/types';

const inputUrl = ref('');
const loading = ref(false);
const errorMsg = ref('');
const result = ref<ValidationResult | null>(null);

const examples = [
  { label: 'Anthology (Vessel Repo)', url: 'gh:falsisdev/anthology-vessel' },
  { label: 'Cinemeta (Stremio v3)', url: 'https://v3-cinemeta.strem.io/manifest.json' },
  {
    label: 'Hexion / Eclipsia (Vessel Repo)',
    url: 'https://raw.githubusercontent.com/miscomisco/eclipsia-vessel/refs/heads/main/repo.json',
  },
];

async function runValidation(customUrl?: string) {
  if (customUrl) inputUrl.value = customUrl;
  const target = inputUrl.value.trim();
  if (!target) return;

  loading.value = true;
  errorMsg.value = '';
  result.value = null;

  try {
    const res = await fetch('/api/validate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ url: target }),
    });
    const data = await res.json();
    if (!res.ok && data.error) {
      errorMsg.value = data.error;
      return;
    }
    result.value = data as ValidationResult;
  } catch {
    errorMsg.value = 'Network error while contacting the validator API.';
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="space-y-6">
    <form class="vessel-surface rounded-2xl p-5 sm:p-6" @submit.prevent="runValidation()">
      <label class="block text-sm font-semibold" for="validator-url">
        Repository or Manifest URL
      </label>
      <p class="mt-1 text-xs" style="color: var(--text-muted);">
        Accepts <code>https://.../repo.json</code>, <code>manifest.json</code>,
        <code>stremio://...</code>, or <code>gh:owner/repo</code> shorthand.
      </p>

      <div class="mt-3 flex flex-col gap-2.5 sm:flex-row">
        <input
          id="validator-url"
          v-model="inputUrl"
          type="text"
          required
          placeholder="gh:owner/repo or https://example.com/manifest.json"
          class="flex-1 rounded-xl border px-4 py-2.5 font-mono text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
        <button
          type="submit"
          :disabled="loading"
          class="vessel-btn-primary shrink-0 rounded-xl px-5 py-2.5 text-sm disabled:opacity-60"
        >
          {{ loading ? 'Validating...' : 'Validate Source' }}
        </button>
      </div>

      <div class="mt-3 flex flex-wrap items-center gap-2">
        <span class="text-xs" style="color: var(--text-subtle);">Try an example:</span>
        <button
          v-for="ex in examples"
          :key="ex.url"
          type="button"
          class="rounded-lg border px-2.5 py-1 text-xs transition-colors hover:opacity-85"
          style="border-color: var(--border); color: var(--text-muted);"
          @click="runValidation(ex.url)"
        >
          {{ ex.label }}
        </button>
      </div>
    </form>

    <div
      v-if="errorMsg"
      class="rounded-2xl border p-4 text-sm"
      style="border-color: var(--rose); background-color: rgba(243, 139, 168, 0.1); color: var(--rose);"
    >
      {{ errorMsg }}
    </div>

    <div v-if="result" class="vessel-surface space-y-5 rounded-2xl p-6">
      <div class="flex flex-wrap items-start justify-between gap-4 border-b pb-4" style="border-color: var(--border);">
        <div>
          <div class="flex flex-wrap items-center gap-2">
            <span
              class="rounded-full px-2.5 py-0.5 text-xs font-bold"
              :style="
                result.valid
                  ? 'background-color: rgba(166, 227, 161, 0.16); color: var(--emerald);'
                  : 'background-color: rgba(243, 139, 168, 0.16); color: var(--rose);'
              "
            >
              {{ result.valid ? '✓ Valid Vessel Source' : '✕ Validation Failed' }}
            </span>
            <span
              v-if="result.sourceType"
              class="rounded-full border px-2.5 py-0.5 text-xs"
              style="border-color: var(--border); color: var(--text-muted);"
            >
              {{ SOURCE_TYPE_LABELS[result.sourceType] }}
            </span>
            <span class="font-mono text-xs" style="color: var(--text-subtle);">
              {{ result.latencyMs }}ms
              <template v-if="result.httpStatus"> · HTTP {{ result.httpStatus }}</template>
            </span>
          </div>

          <h2 v-if="result.name" class="mt-2.5 text-xl font-bold">{{ result.name }}</h2>
          <p v-if="result.description" class="mt-1 text-sm" style="color: var(--text-muted);">
            {{ result.description }}
          </p>
        </div>

        <div v-if="result.valid" class="flex flex-wrap gap-2">
          <a
            :href="`/submit?url=${encodeURIComponent(inputUrl.trim())}`"
            class="vessel-btn-primary rounded-xl px-4 py-2 text-xs"
          >
            Submit to Store
          </a>
          <a
            :href="buildInstallDeepLink(inputUrl.trim())"
            class="vessel-btn-secondary rounded-xl px-4 py-2 text-xs"
          >
            Test in Vessel
          </a>
        </div>
      </div>

      <!-- Errors -->
      <div v-if="result.errors.length > 0" class="space-y-1.5">
        <h3 class="text-xs font-semibold tracking-wider uppercase" style="color: var(--rose);">
          Errors
        </h3>
        <ul class="list-disc space-y-1 pl-5 text-sm" style="color: var(--rose);">
          <li v-for="(err, idx) in result.errors" :key="idx">{{ err }}</li>
        </ul>
      </div>

      <!-- Warnings -->
      <div v-if="result.warnings.length > 0" class="space-y-1.5">
        <h3 class="text-xs font-semibold tracking-wider uppercase" style="color: var(--amber);">
          Warnings
        </h3>
        <ul class="list-disc space-y-1 pl-5 text-xs" style="color: var(--amber);">
          <li v-for="(w, idx) in result.warnings" :key="idx">{{ w }}</li>
        </ul>
      </div>

      <!-- Summary Grid -->
      <div v-if="result.valid" class="grid gap-3 sm:grid-cols-3">
        <div class="rounded-xl border p-3.5" style="border-color: var(--border); background-color: var(--bg-elevated);">
          <div class="text-[11px] uppercase" style="color: var(--text-subtle);">Plugins Found</div>
          <div class="mt-1 text-xl font-bold">{{ result.pluginCount }}</div>
        </div>
        <div class="rounded-xl border p-3.5" style="border-color: var(--border); background-color: var(--bg-elevated);">
          <div class="text-[11px] uppercase" style="color: var(--text-subtle);">Categories</div>
          <div class="mt-1 text-sm font-medium capitalize">
            {{ result.categories.join(', ') || 'General' }}
          </div>
        </div>
        <div class="rounded-xl border p-3.5" style="border-color: var(--border); background-color: var(--bg-elevated);">
          <div class="text-[11px] uppercase" style="color: var(--text-subtle);">Languages</div>
          <div class="mt-1 font-mono text-sm uppercase">
            {{ result.languages.join(', ') || 'EN' }}
          </div>
        </div>
      </div>

      <!-- Plugin List Preview -->
      <div v-if="result.plugins.length > 0" class="space-y-2">
        <h3 class="text-xs font-semibold tracking-wider uppercase" style="color: var(--text-subtle);">
          Detected Plugins ({{ result.plugins.length }})
        </h3>
        <div class="grid max-h-72 gap-2 overflow-y-auto sm:grid-cols-2">
          <div
            v-for="p in result.plugins"
            :key="p.id"
            class="rounded-xl border p-3 text-xs"
            style="border-color: var(--border); background-color: var(--bg-elevated);"
          >
            <div class="flex items-center justify-between gap-2">
              <strong class="truncate">{{ p.name }}</strong>
              <code v-if="p.version" style="color: var(--text-subtle);">v{{ p.version }}</code>
            </div>
            <p v-if="p.description" class="mt-1 line-clamp-1" style="color: var(--text-muted);">
              {{ p.description }}
            </p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
