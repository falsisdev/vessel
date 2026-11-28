<script setup lang="ts">
import { ref, shallowRef } from 'vue'
import { Download, Play, Plus, QrCode, Trash2, Upload, X, Zap } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useStudio } from '@/composables/useStudio'
import { useTheme } from '@/composables/useTheme'
import { pushToast } from '@/composables/useVesselEvents'
import type {
  AutomationRule,
  CompanionShareOffer,
  RuleAction,
  RuleCondition,
  RuleTrigger,
  StudioScreenKind,
} from '@/types/vessel'

const { activeTheme, themes } = useTheme()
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
const importInputRef = ref<HTMLInputElement | null>(null)

// Multi-trigger, condition & chained-action builder state
const ruleName = ref('Özel Akıllı Kestirme')
const triggerType = ref<RuleTrigger['type']>('playback_start')
const triggerTime = ref('22:00')
const triggerScreen = ref<StudioScreenKind>('live_tv')
const triggerFullscreen = ref(true)

const conditionLogic = ref<'all' | 'any'>('all')
const useTimeCondition = ref(false)
const condStartHhmm = ref('21:00')
const condEndHhmm = ref('06:00')
const useMediaCondition = ref(false)
const condMediaType = ref('anime')

const draftActions = ref<RuleAction[]>([
  { type: 'switch_workspace_profile', profileId: 'cinema_minimal' },
])

// Next action to append to chain
const nextActionType = ref<RuleAction['type']>('apply_theme')
const actProfileId = ref('cinema_minimal')
const actThemeId = ref('catppuccin-mocha')
const actScreen = ref<StudioScreenKind>('home')
const actTabsEnabled = ref(true)
const actNotifyText = ref('Stüdyo kestirmesi çalıştırıldı')

function appendDraftAction(): void {
  let built: RuleAction
  switch (nextActionType.value) {
    case 'switch_workspace_profile':
      built = { type: 'switch_workspace_profile', profileId: actProfileId.value }
      break
    case 'apply_theme':
      built = { type: 'apply_theme', themeId: actThemeId.value }
      break
    case 'toggle_browser_tabs':
      built = { type: 'toggle_browser_tabs', enabled: actTabsEnabled.value }
      break
    case 'navigate_screen':
      built = { type: 'navigate_screen', screen: actScreen.value }
      break
    case 'show_notification':
      built = {
        type: 'show_notification',
        title: ruleName.value.trim() || 'Vessel Kestirme',
        message: actNotifyText.value.trim() || 'Aksiyon uygulandı',
      }
      break
    default:
      built = { type: 'switch_workspace_profile', profileId: actProfileId.value }
  }
  draftActions.value = [...draftActions.value, built]
}

function removeDraftAction(idx: number): void {
  draftActions.value = draftActions.value.filter((_, i) => i !== idx)
}

function describeAction(act: RuleAction): string {
  switch (act.type) {
    case 'switch_workspace_profile':
      return `Profil: ${studioState.value.profiles.find((p) => p.id === act.profileId)?.name ?? act.profileId}`
    case 'apply_theme':
      return `Tema: ${themes.value.find((t) => t.id === act.themeId)?.name ?? act.themeId}`
    case 'toggle_browser_tabs':
      return `Sekmeler: ${act.enabled ? 'Aç' : 'Kapat'}`
    case 'navigate_screen':
      return `Sayfaya Git: ${act.screen}`
    case 'set_nav_layout':
      return `Menü Düzeni: ${act.layout}`
    case 'show_notification':
      return `Bildirim: ${act.message}`
    default:
      return act.type
  }
}

function buildTrigger(): RuleTrigger {
  switch (triggerType.value) {
    case 'time_schedule':
      return { type: 'time_schedule', timeHhmm: triggerTime.value || '22:00', days: [] }
    case 'screen_enter':
      return { type: 'screen_enter', screen: triggerScreen.value }
    case 'fullscreen_changed':
      return { type: 'fullscreen_changed', fullscreen: triggerFullscreen.value }
    case 'app_launch':
      return { type: 'app_launch' }
    case 'playback_start':
      return { type: 'playback_start' }
    case 'playback_end':
      return { type: 'playback_end' }
    default:
      return { type: 'manual' }
  }
}

function saveNewRule(): void {
  if (!draftActions.value.length) {
    pushToast('warn', 'En az bir aksiyon ekleyin.')
    return
  }
  const conditions: RuleCondition[] = []
  if (useTimeCondition.value) {
    conditions.push({ type: 'time_between', startHhmm: condStartHhmm.value, endHhmm: condEndHhmm.value })
  }
  if (useMediaCondition.value) {
    conditions.push({ type: 'media_type_is', mediaType: condMediaType.value })
  }
  const rule: AutomationRule = {
    id: `rule-${Date.now()}`,
    name: ruleName.value.trim() || 'Akıllı Kestirme',
    enabled: true,
    trigger: buildTrigger(),
    conditionLogic: conditionLogic.value,
    conditions,
    actions: [...draftActions.value],
  }
  void saveRules([...automationRules.value, rule])
  pushToast('info', 'Kestirme kuralı kaydedildi.')
}

function addQuickTemplate(kind: 'night' | 'playback' | 'tv' | 'arc'): void {
  const templates: Record<typeof kind, AutomationRule> = {
    night: {
      id: `rule-${Date.now()}`,
      name: 'Gece Sinema + Bildirim',
      enabled: true,
      trigger: { type: 'time_schedule', timeHhmm: '22:00', days: [] },
      conditionLogic: 'all',
      conditions: [],
      actions: [
        { type: 'switch_workspace_profile', profileId: 'cinema_minimal' },
        { type: 'toggle_browser_tabs', enabled: false },
        { type: 'show_notification', title: 'Gece Modu', message: 'Sinema Minimal aktif edildi' },
      ],
    },
    playback: {
      id: `rule-${Date.now()}`,
      name: 'Oynatma Başlayınca Odak Modu',
      enabled: true,
      trigger: { type: 'playback_start' },
      conditionLogic: 'all',
      conditions: [],
      actions: [
        { type: 'show_notification', title: 'Oynatma Başladı', message: 'İyi seyirler!' },
      ],
    },
    tv: {
      id: `rule-${Date.now()}`,
      name: 'Canlı TV Açılınca Kodi Paneli',
      enabled: true,
      trigger: { type: 'screen_enter', screen: 'live_tv' },
      conditionLogic: 'all',
      conditions: [],
      actions: [
        { type: 'switch_workspace_profile', profileId: 'kodi_dashboard' },
      ],
    },
    arc: {
      id: `rule-${Date.now()}`,
      name: 'Açılışta Çoklu Sekmeli Arc Çalışma Alanı',
      enabled: true,
      trigger: { type: 'app_launch' },
      conditionLogic: 'all',
      conditions: [],
      actions: [
        { type: 'switch_workspace_profile', profileId: 'arc_station' },
        { type: 'toggle_browser_tabs', enabled: true },
      ],
    },
  }
  void saveRules([...automationRules.value, templates[kind]])
  pushToast('info', `${templates[kind].name} eklendi.`)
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
              <strong>Çalışma Alanları, Çoklu Kestirmeler &amp; TV Eşitleme</strong>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="automationModalOpen = false">
              <X :size="14" /> Kapat
            </button>
          </div>

          <section class="am-section">
            <strong>Hazır Stüdyo Profilleri &amp; Dışa Aktarım</strong>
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
            <div class="am-head">
              <strong>Kestirme Otomasyon Kuralları (Tetikleyici → Koşullar → Çoklu Aksiyon)</strong>
            </div>

            <div class="am-presets">
              <span class="v-muted" style="font-size: 0.76rem">Hızlı Şablonlar:</span>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('night')">+ Gece Sineması</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('playback')">+ Oynatma Odak</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('tv')">+ Canlı TV Kodi</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('arc')">+ Açılış Arc Sekmeler</button>
            </div>

            <div class="am-builder-grid">
              <div class="am-row-block">
                <label class="am-lbl">Kural Adı &amp; Tetikleyici</label>
                <div class="am-presets">
                  <input v-model="ruleName" type="text" class="v-input" style="flex: 1 1 180px" placeholder="Kural adı" />
                  <select v-model="triggerType" class="v-select">
                    <option value="app_launch">Uygulama Açılışı</option>
                    <option value="screen_enter">Sayfaya Girince</option>
                    <option value="playback_start">Oynatma Başlayınca</option>
                    <option value="playback_end">Oynatma Bitince</option>
                    <option value="fullscreen_changed">Tam Ekran Değişince</option>
                    <option value="time_schedule">Belirli Saatte</option>
                    <option value="manual">Manuel Kestirme</option>
                  </select>
                  <input v-if="triggerType === 'time_schedule'" v-model="triggerTime" type="time" class="v-input" style="max-width: 115px" />
                  <select v-if="triggerType === 'screen_enter'" v-model="triggerScreen" class="v-select">
                    <option value="home">Ana Sayfa</option>
                    <option value="search">Ara</option>
                    <option value="library">Kitaplık</option>
                    <option value="live_tv">Canlı TV</option>
                    <option value="downloads">İndirilenler</option>
                    <option value="player_hud">Oynatıcı</option>
                  </select>
                  <select v-if="triggerType === 'fullscreen_changed'" v-model="triggerFullscreen" class="v-select">
                    <option :value="true">Tam Ekrana Geçince</option>
                    <option :value="false">Tam Ekrandan Çıkınca</option>
                  </select>
                </div>
              </div>

              <div class="am-row-block">
                <label class="am-lbl">Koşullar (İsteğe Bağlı · VE/VEYA)</label>
                <div class="am-presets">
                  <select v-model="conditionLogic" class="v-select">
                    <option value="all">Tüm koşullar tutarsa (VE)</option>
                    <option value="any">Herhangi biri tutarsa (VEYA)</option>
                  </select>
                  <label class="am-chk"><input v-model="useTimeCondition" type="checkbox" /> Saat Aralığı</label>
                  <template v-if="useTimeCondition">
                    <input v-model="condStartHhmm" type="time" class="v-input" style="max-width: 105px" />
                    <span>–</span>
                    <input v-model="condEndHhmm" type="time" class="v-input" style="max-width: 105px" />
                  </template>
                  <label class="am-chk"><input v-model="useMediaCondition" type="checkbox" /> Medya Türü</label>
                  <select v-if="useMediaCondition" v-model="condMediaType" class="v-select">
                    <option value="movie">Film</option>
                    <option value="series">Dizi</option>
                    <option value="anime">Anime</option>
                    <option value="live">Canlı</option>
                  </select>
                </div>
              </div>

              <div class="am-row-block">
                <label class="am-lbl">Aksiyon Zinciri ({{ draftActions.length }} aksiyon)</label>
                <div class="am-presets">
                  <select v-model="nextActionType" class="v-select">
                    <option value="switch_workspace_profile">Çalışma Alanı Profiline Geç</option>
                    <option value="apply_theme">Tema Değiştir</option>
                    <option value="toggle_browser_tabs">Sekmeleri Aç / Kapat</option>
                    <option value="navigate_screen">Sayfaya Git</option>
                    <option value="show_notification">Bildirim Göster</option>
                  </select>
                  <select v-if="nextActionType === 'switch_workspace_profile'" v-model="actProfileId" class="v-select">
                    <option v-for="prof in studioState.profiles" :key="prof.id" :value="prof.id">{{ prof.name }}</option>
                  </select>
                  <select v-if="nextActionType === 'apply_theme'" v-model="actThemeId" class="v-select">
                    <option v-for="th in themes" :key="th.id" :value="th.id">{{ th.name }}</option>
                  </select>
                  <select v-if="nextActionType === 'toggle_browser_tabs'" v-model="actTabsEnabled" class="v-select">
                    <option :value="true">Sekmeleri Aç</option>
                    <option :value="false">Sekmeleri Kapat</option>
                  </select>
                  <select v-if="nextActionType === 'navigate_screen'" v-model="actScreen" class="v-select">
                    <option value="home">Ana Sayfa</option>
                    <option value="search">Ara</option>
                    <option value="library">Kitaplık</option>
                    <option value="live_tv">Canlı TV</option>
                    <option value="downloads">İndirilenler</option>
                  </select>
                  <input v-if="nextActionType === 'show_notification'" v-model="actNotifyText" type="text" class="v-input" placeholder="Bildirim metni" />
                  <button type="button" class="v-btn v-btn-sm" @click="appendDraftAction">+ Zincire Ekle</button>
                  <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="saveNewRule">
                    <Plus :size="13" /> Kuralı Kaydet
                  </button>
                </div>

                <div v-if="draftActions.length" class="am-presets">
                  <span v-for="(da, idx) in draftActions" :key="idx" class="v-badge v-badge-accent">
                    {{ describeAction(da) }}
                    <button type="button" class="badge-x" @click="removeDraftAction(idx)">×</button>
                  </span>
                </div>
              </div>
            </div>

            <div class="am-rules">
              <div v-for="r in automationRules" :key="r.id" class="am-rule-row">
                <label class="rule-left">
                  <input :checked="r.enabled" type="checkbox" @change="toggleRule(r.id)" />
                  <strong>{{ r.name }}</strong>
                  <span class="v-badge">{{ r.trigger.type }}</span>
                  <span v-for="(act, aIdx) in r.actions" :key="aIdx" class="v-badge v-badge-accent">
                    {{ describeAction(act) }}
                  </span>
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
  width: min(860px, 100%);
  max-height: 88vh;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 0.9rem;
}
.am-head,
.am-title,
.am-presets,
.am-rule-row,
.rule-left,
.rule-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.45rem;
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
.am-builder-grid {
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
  padding: 0.65rem;
  border-radius: 10px;
  border: 1px solid var(--vessel-border);
  background: var(--vessel-bg-surface);
}
.am-row-block {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}
.am-lbl {
  font-size: 0.75rem;
  font-weight: 700;
  color: var(--vessel-text-muted);
}
.am-chk {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  font-size: 0.8rem;
}
.badge-x {
  border: none;
  background: transparent;
  color: inherit;
  cursor: pointer;
  font-weight: 800;
  padding: 0 0 0 4px;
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
