<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { CATEGORY_OPTIONS, type ValidationResult } from '@/lib/types';

const props = defineProps<{
  turnstileSiteKey: string;
  initialUrl?: string;
}>();

const requestType = ref<'addon' | 'shortcode' | 'both'>('both');
const sourceUrl = ref(props.initialUrl || '');
const name = ref('');
const requestedShortcode = ref('');
const description = ref('');
const authorName = ref('');
const contact = ref('');
const notes = ref('');
const selectedCategories = ref<string[]>(['movie', 'series']);
const languagesInput = ref('en');

const validating = ref(false);
const validation = ref<ValidationResult | null>(null);
const submitting = ref(false);
const turnstileToken = ref('');
const errorMsg = ref('');
const successMsg = ref('');

function toggleCategory(cat: string) {
  if (selectedCategories.value.includes(cat)) {
    selectedCategories.value = selectedCategories.value.filter((c) => c !== cat);
  } else {
    selectedCategories.value = [...selectedCategories.value, cat];
  }
}

async function probeSource() {
  if (!sourceUrl.value.trim()) return;
  validating.value = true;
  errorMsg.value = '';
  validation.value = null;

  try {
    const res = await fetch('/api/validate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ url: sourceUrl.value.trim() }),
    });
    const data = (await res.json()) as ValidationResult & { error?: string };
    if (!res.ok && data.error) {
      errorMsg.value = data.error;
      return;
    }
    validation.value = data;
    if (data.valid) {
      if (!name.value && data.name) name.value = data.name;
      if (!description.value && data.description) description.value = data.description;
      if (!authorName.value && data.author) authorName.value = data.author;
      if (data.categories.length > 0) selectedCategories.value = [...data.categories];
      if (data.languages.length > 0) languagesInput.value = data.languages.join(', ');
    }
  } catch {
    errorMsg.value = 'Could not validate the source URL right now.';
  } finally {
    validating.value = false;
  }
}

async function handleSubmit() {
  errorMsg.value = '';
  successMsg.value = '';

  if (props.turnstileSiteKey && !turnstileToken.value) {
    errorMsg.value = 'Please complete the Turnstile security check below.';
    return;
  }

  submitting.value = true;
  try {
    const langs = languagesInput.value
      .split(',')
      .map((s) => s.trim().toLowerCase())
      .filter(Boolean);

    const res = await fetch('/api/submissions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        requestType: requestType.value,
        sourceUrl: sourceUrl.value.trim(),
        name: name.value.trim() || undefined,
        requestedShortcode:
          requestType.value === 'addon' ? undefined : requestedShortcode.value.trim() || undefined,
        description: description.value.trim() || undefined,
        categories: selectedCategories.value,
        languages: langs.length > 0 ? langs : ['en'],
        authorName: authorName.value.trim(),
        contact: contact.value.trim() || undefined,
        notes: notes.value.trim() || undefined,
        turnstileToken: turnstileToken.value,
      }),
    });

    const data = (await res.json()) as { ok?: boolean; error?: string; message?: string };
    if (!res.ok || !data.ok) {
      errorMsg.value = data.error || 'Submission failed. Please check your inputs.';
      return;
    }

    successMsg.value =
      data.message || 'Submission received! A maintainer will review it shortly.';
    sourceUrl.value = '';
    name.value = '';
    requestedShortcode.value = '';
    description.value = '';
    notes.value = '';
    validation.value = null;
  } catch {
    errorMsg.value = 'Network error while submitting request.';
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  if (!props.turnstileSiteKey) return;
  const w = window as unknown as {
    onVesselTurnstileSuccess?: (token: string) => void;
    onVesselTurnstileExpired?: () => void;
  };
  w.onVesselTurnstileSuccess = (token: string) => {
    turnstileToken.value = token;
  };
  w.onVesselTurnstileExpired = () => {
    turnstileToken.value = '';
  };

  if (!document.querySelector('script[data-turnstile]')) {
    const script = document.createElement('script');
    script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js';
    script.async = true;
    script.defer = true;
    script.setAttribute('data-turnstile', '1');
    document.head.appendChild(script);
  }
});
</script>

<template>
  <form class="vessel-surface space-y-6 rounded-2xl p-6 sm:p-8" @submit.prevent="handleSubmit">
    <!-- Request Type -->
    <div>
      <label class="block text-sm font-semibold">What are you requesting?</label>
      <div class="mt-2.5 grid gap-2.5 sm:grid-cols-3">
        <button
          v-for="opt in [
            { id: 'both', title: 'Addon + Shortcode', desc: 'List in store & register shortcode' },
            { id: 'addon', title: 'Addon Store Only', desc: 'List in the web directory' },
            { id: 'shortcode', title: 'Shortcode Only', desc: 'Register a short code in Gist' },
          ]"
          :key="opt.id"
          type="button"
          class="rounded-xl border p-3.5 text-left transition-colors"
          :style="
            requestType === opt.id
              ? 'border-color: var(--accent); background-color: var(--accent-soft);'
              : 'border-color: var(--border); background-color: var(--bg-elevated);'
          "
          @click="requestType = opt.id as 'addon' | 'shortcode' | 'both'"
        >
          <div class="text-sm font-semibold">{{ opt.title }}</div>
          <div class="mt-0.5 text-xs" style="color: var(--text-muted);">{{ opt.desc }}</div>
        </button>
      </div>
    </div>

    <!-- Source URL + Live Probe -->
    <div>
      <label class="block text-sm font-semibold" for="sub-url">
        Source URL <span style="color: var(--rose);">*</span>
      </label>
      <p class="mt-0.5 text-xs" style="color: var(--text-muted);">
        Must resolve to a valid Vessel <code>repo.json</code>, Vessel <code>manifest.json</code>,
        Stremio v3 <code>manifest.json</code>, or Nuvio manifest (<code>https://</code> or
        <code>gh:owner/repo</code>).
      </p>
      <div class="mt-2 flex flex-col gap-2 sm:flex-row">
        <input
          id="sub-url"
          v-model="sourceUrl"
          type="text"
          required
          placeholder="gh:owner/repo or https://.../repo.json"
          class="flex-1 rounded-xl border px-3.5 py-2.5 font-mono text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
        <button
          type="button"
          :disabled="validating || !sourceUrl.trim()"
          class="vessel-btn-secondary shrink-0 rounded-xl px-4 py-2.5 text-xs disabled:opacity-50"
          @click="probeSource"
        >
          {{ validating ? 'Checking...' : 'Test & Auto-Fill' }}
        </button>
      </div>

      <div
        v-if="validation"
        class="mt-2.5 rounded-xl border px-3.5 py-2.5 text-xs"
        :style="
          validation.valid
            ? 'border-color: var(--emerald); background-color: rgba(166, 227, 161, 0.1); color: var(--emerald);'
            : 'border-color: var(--rose); background-color: rgba(243, 139, 168, 0.1); color: var(--rose);'
        "
      >
        <template v-if="validation.valid">
          ✓ Verified {{ validation.sourceType }} — {{ validation.name }} ({{ validation.pluginCount }}
          plugins detected, {{ validation.latencyMs }}ms)
        </template>
        <template v-else>
          ✕ {{ validation.errors[0] || 'Manifest validation failed.' }}
        </template>
      </div>
    </div>

    <!-- Name + Shortcode -->
    <div class="grid gap-4 sm:grid-cols-2">
      <div>
        <label class="block text-sm font-semibold" for="sub-name">
          Display Name <span style="color: var(--rose);">*</span>
        </label>
        <input
          id="sub-name"
          v-model="name"
          type="text"
          required
          placeholder="e.g. Anthology Vessel"
          class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
      </div>

      <div v-if="requestType !== 'addon'">
        <label class="block text-sm font-semibold" for="sub-code">
          Requested Shortcode <span style="color: var(--rose);">*</span>
        </label>
        <input
          id="sub-code"
          v-model="requestedShortcode"
          type="text"
          :required="requestType !== 'addon'"
          placeholder="e.g. myrepo (2-24 lowercase chars)"
          class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 font-mono text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
      </div>
    </div>

    <!-- Description -->
    <div>
      <label class="block text-sm font-semibold" for="sub-desc">Description</label>
      <textarea
        id="sub-desc"
        v-model="description"
        rows="3"
        placeholder="Briefly describe what this repository or addon provides..."
        class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm outline-none"
        style="
          border-color: var(--border-strong);
          background-color: var(--bg-elevated);
          color: var(--text);
        "
      />
    </div>

    <!-- Categories -->
    <div>
      <label class="block text-sm font-semibold">Categories</label>
      <div class="mt-2 flex flex-wrap gap-2">
        <button
          v-for="cat in CATEGORY_OPTIONS"
          :key="cat.id"
          type="button"
          class="rounded-full px-3 py-1 text-xs font-medium transition-colors"
          :style="
            selectedCategories.includes(cat.id)
              ? 'background-color: var(--accent); color: var(--accent-fg);'
              : 'background-color: var(--bg-elevated); color: var(--text-muted); border: 1px solid var(--border);'
          "
          @click="toggleCategory(cat.id)"
        >
          {{ cat.label }}
        </button>
      </div>
    </div>

    <!-- Author / Languages / Contact -->
    <div class="grid gap-4 sm:grid-cols-3">
      <div>
        <label class="block text-sm font-semibold" for="sub-author">
          Author / Maintainer <span style="color: var(--rose);">*</span>
        </label>
        <input
          id="sub-author"
          v-model="authorName"
          type="text"
          required
          placeholder="GitHub handle or name"
          class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
      </div>

      <div>
        <label class="block text-sm font-semibold" for="sub-langs">Languages (ISO)</label>
        <input
          id="sub-langs"
          v-model="languagesInput"
          type="text"
          placeholder="en, tr, de"
          class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 font-mono text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
      </div>

      <div>
        <label class="block text-sm font-semibold" for="sub-contact">Contact / GitHub URL</label>
        <input
          id="sub-contact"
          v-model="contact"
          type="text"
          placeholder="Optional (for review questions)"
          class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm outline-none"
          style="
            border-color: var(--border-strong);
            background-color: var(--bg-elevated);
            color: var(--text);
          "
        />
      </div>
    </div>

    <!-- Notes -->
    <div>
      <label class="block text-sm font-semibold" for="sub-notes">Reviewer Notes (Optional)</label>
      <textarea
        id="sub-notes"
        v-model="notes"
        rows="2"
        placeholder="Any notes for the reviewer (e.g. open-source repo link, special setup)..."
        class="mt-1.5 w-full rounded-xl border px-3.5 py-2.5 text-sm outline-none"
        style="
          border-color: var(--border-strong);
          background-color: var(--bg-elevated);
          color: var(--text);
        "
      />
    </div>

    <!-- Turnstile Widget -->
    <div v-if="turnstileSiteKey">
      <div
        class="cf-turnstile"
        :data-sitekey="turnstileSiteKey"
        data-callback="onVesselTurnstileSuccess"
        data-expired-callback="onVesselTurnstileExpired"
      />
    </div>

    <!-- Messages -->
    <div
      v-if="errorMsg"
      class="rounded-xl border px-4 py-3 text-sm"
      style="border-color: var(--rose); background-color: rgba(243, 139, 168, 0.1); color: var(--rose);"
    >
      {{ errorMsg }}
    </div>

    <div
      v-if="successMsg"
      class="rounded-xl border px-4 py-3 text-sm"
      style="border-color: var(--emerald); background-color: rgba(166, 227, 161, 0.1); color: var(--emerald);"
    >
      {{ successMsg }}
    </div>

    <div class="flex items-center justify-end gap-3 pt-2">
      <button
        type="submit"
        :disabled="submitting"
        class="vessel-btn-primary rounded-xl px-6 py-3 text-sm disabled:opacity-60"
      >
        {{ submitting ? 'Verifying & Submitting...' : 'Submit Request' }}
      </button>
    </div>
  </form>
</template>
