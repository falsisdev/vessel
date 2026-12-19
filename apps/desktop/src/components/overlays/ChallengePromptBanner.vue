<script setup lang="ts">
import { ref } from 'vue'
import { GlobeLock, Loader2 } from 'lucide-vue-next'
import { vesselApi, type ParsedChallengeError } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { pushToast } from '@/composables/useVesselEvents'

const props = defineProps<{
  challenge: ParsedChallengeError
  title?: string
}>()

const emit = defineEmits<{
  verified: []
}>()

const { t } = useI18n()
const verifying = ref(false)

async function startVerification(): Promise<void> {
  if (verifying.value) return
  verifying.value = true
  try {
    await vesselApi.solveChallengeInteractive(props.challenge.url)
    pushToast('info', t('overlay.challenge_verified'))
    emit('verified')
  } catch (err) {
    const msg = String(err)
    if (!msg.includes('VesselCancelledError')) {
      pushToast('error', msg)
    }
  } finally {
    verifying.value = false
  }
}
</script>

<template>
  <div class="v-card challenge-banner">
    <div class="challenge-info">
      <GlobeLock :size="18" class="challenge-icon" />
      <div class="challenge-copy">
        <strong v-if="title">{{ title }}</strong>
        <span class="v-muted">
          {{ t('overlay.challenge_required_desc', { host: challenge.host }) }}
        </span>
      </div>
    </div>
    <button
      type="button"
      class="v-btn v-btn-primary challenge-btn"
      :disabled="verifying"
      @click="startVerification"
    >
      <Loader2 v-if="verifying" :size="14" class="spin" />
      <span>{{ verifying ? t('overlay.challenge_verifying') : t('overlay.challenge_verify_btn') }}</span>
    </button>
  </div>
</template>

<style scoped>
.challenge-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.85rem;
  flex-wrap: wrap;
}

.challenge-info {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  min-width: 0;
}

.challenge-icon {
  color: var(--vessel-warning);
  flex-shrink: 0;
}

.challenge-copy {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  font-size: 0.88rem;
}

.challenge-btn {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  white-space: nowrap;
}

.spin {
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}
</style>
