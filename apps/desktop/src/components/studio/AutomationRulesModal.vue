<script setup lang="ts">
import { ref, shallowRef } from 'vue'
import { Download, Play, Plus, QrCode, Trash2, Upload, X, Zap } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useTheme } from '@/composables/useTheme'
import { useStudio } from '@/composables/useStudio'
import { pushToast } from '@/composables/useVesselEvents'
import type { AutomationRule, CompanionShareOffer } from '@/types/vessel'

const { activeTheme } = useTheme()
const {
  studioState,
  activeProfile,
  automationRules,
  automationModalOpen,
  activateProfile,
  saveRules,
  evaluateAutomationTrigger,
} = useStudio()

const companionOffer = shallowRef<CompanionShareOffer | null>(null)
const newRuleName = ref('Gece Sinema Kuralı')
const newRuleTime = ref('22:00')
const newRuleProfileId = ref('cinema_minimal')
const importInputRef = ref<HTMLInputElement | null>(null)

function addTimeProfileRule(): void {
  const rule: AutomationRule = {
    id: `rule-${Date.now()}`,
    name: newRuleName.value.trim() || 'Akıllı Kural',
    enabled: true,
    trigger: { type: 'time_schedule', timeHhmm: newRuleTime.value || '22:00', days: [] },
    conditionLogic: 'all',
    conditions: [],
    actions: [
      { type: 'switch_workspace_profile', profileId: newRuleProfileId.value },
      { type: 'show_notification', title: 'Vessel Kestirme', message: `${newRuleName.value} uygulandı` },
    ],
  }
  void saveRules([...automationRules.value, rule])
  pushToast('info', 'Kestirme kuralı eklendi.')
}

function toggleRule(ruleId: string): void {
  void saveRules(
    automationRules.value.map((r) => (r.id === ruleId ? { ...r, enabled: !r.enabled } : r)),
  )
}

function removeRule(ruleId: string): void {
  void saveRules(automationRules.value.filter((r) => r.id !== ruleId))
}

async function runRuleNow(rule: AutomationRule): Promise<void> {
  await evaluateAutomationTrigger(rule.trigger.type)
  for (const act of rule.actions) {
    if (act.type === 'switch_workspace_profile') {
      await activateProfile(act.profileId)
    }
  }
  pushToast('info', `Kural çalıştırıldı: ${rule.name}`)
}

async function exportActivePreset(): Promise<void> {
  try {
    const json = isTauriRuntime()
      ? await vesselApi.exportStudioPreset(activeProfile.value.id, activeTheme.value)
      : JSON.stringify({ schemaVersion: 1, profile: activeProfile.value, theme: activeTheme.value, rules: automationRules.value }, null, 2)
    const blob = new Blob([json], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${activeProfile.value.id}.layout.vessel`
    a.click()
    URL.revokeObjectURL(url)
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function handleImportFile(ev: Event): Promise<void> {
  const file = (ev.target as HTMLInputElement).files?.[0]
  if (!file) return
  try {
    const raw = await file.text()
    if (isTauriRuntime()) {
      await vesselApi.importStudioPreset(raw)
      window.location.reload()
    }
  } catch (err) {
    pushToast('error', String(err))
  }
}

async function startCompanionTvShare(): Promise<void> {
  if (!isTauriRuntime()) return
  try {
    companionOffer.value = await vesselApi.publishCompanionTvBlueprint(activeProfile.value.id)
  } catch (err) {
    pushToast('error', String(err))
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-pop">
      <div v-if="automationModalOpen" class="studio-backdrop" @click.self="automationModalOpen = false">
        <div class="v-card automation-modal">
          <div class="am-head">
            <div class="am-title">
              <Zap :size="18" />
              <strong>Çalışma Alanları, Kestirmeler ve TV Eşitleme</strong>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="automationModalOpen = false">
              <X :size="14" /> Kapat
            </button>
          </div>

          <section class="am-section">
            <strong>Hazır Stüdyo Profilleri (5 Önayar)</strong>
            <div class="am-presets">
              <button
                v-for="prof in studioState.profiles"
                :key="prof.id"
                type="button"
                class="v-btn v-btn-sm"
                :class="{ 'v-btn-primary': activeProfile.id === prof.id }"
                @click="activateProfile(prof.id)"
              >
                {{ prof.name }}
              </button>
            </div>
            <div class="am-presets">
              <button type="button" class="v-btn v-btn-sm" @click="exportActivePreset">
                <Download :size="13" /> .layout.vessel Dışa Aktar
              </button>
              <button type="button" class="v-btn v-btn-sm" @click="importInputRef?.click()">
                <Upload :size="13" /> Şablon İçe Aktar
              </button>
              <input ref="importInputRef" type="file" accept=".vessel,.json" hidden @change="handleImportFile" />
              <button type="button" class="v-btn v-btn-sm" @click="startCompanionTvShare">
                <QrCode :size="13" /> Android TV'ye Gönder (LAN)
              </button>
            </div>
            <div v-if="companionOffer" class="v-card companion-box">
              <strong>TV Eşleştirme Adresi (180 sn geçerli · PIN: {{ companionOffer.pin }})</strong>
              <code>{{ companionOffer.url }}</code>
            </div>
          </section>

          <section class="am-section">
            <strong>Akıllı Kural Oluştur (Apple Kestirmeler Tarzı)</strong>
            <div class="am-builder">
              <input v-model="newRuleName" type="text" class="v-input" placeholder="Kural adı" />
              <input v-model="newRuleTime" type="time" class="v-input" style="max-width: 120px" />
              <select v-model="newRuleProfileId" class="v-select">
                <option v-for="prof in studioState.profiles" :key="prof.id" :value="prof.id">
                  Profile Geç: {{ prof.name }}
                </option>
              </select>
              <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="addTimeProfileRule">
                <Plus :size="13" /> Kural Ekle
              </button>
            </div>

            <div class="am-rules">
              <div v-for="r in automationRules" :key="r.id" class="am-rule-row">
                <label class="rule-left">
                  <input :checked="r.enabled" type="checkbox" @change="toggleRule(r.id)" />
                  <strong>{{ r.name }}</strong>
                  <span class="v-badge">{{ r.trigger.type }}</span>
                </label>
                <div class="rule-actions">
                  <button type="button" class="v-btn v-btn-sm" @click="runRuleNow(r)">
                    <Play :size="12" /> Çalıştır
                  </button>
                  <button type="button" class="v-btn v-btn-sm v-btn-danger" @click="removeRule(r.id)">
                    <Trash2 :size="12" />
                  </button>
                </div>
              </div>
            </div>
          </section>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.studio-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(5, 6, 12, 0.72);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 120;
  padding: 1rem;
}
.automation-modal {
  width: min(760px, 100%);
  max-height: 86vh;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 1rem;
}
.am-head,
.am-title,
.am-presets,
.am-builder,
.am-rule-row,
.rule-left,
.rule-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
}
.am-head,
.am-rule-row {
  justify-content: space-between;
}
.am-section {
  display: flex;
  flex-direction: column;
  gap: 0.55rem;
  padding: 0.75rem;
  border-radius: var(--vessel-radius);
  background: var(--vessel-bg-elevated);
}
.am-rules {
  display: flex;
  flex-direction: column;
  gap: 0.45rem;
}
.am-rule-row {
  padding: 0.45rem 0.65rem;
  border-radius: 8px;
  background: var(--vessel-bg-surface);
}
.companion-box {
  padding: 0.6rem 0.8rem;
  border: 1px dashed var(--vessel-accent);
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}
</style>
