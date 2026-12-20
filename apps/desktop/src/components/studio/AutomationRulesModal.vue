<script setup lang="ts">
import { onMounted, onUnmounted, ref, shallowRef } from 'vue'
import { Download, Play, Plus, QrCode, Trash2, Upload, X, Zap } from 'lucide-vue-next'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { useI18n } from '@/composables/useI18n'
import { useStudio } from '@/composables/useStudio'
import { useTheme } from '@/composables/useTheme'
import { pushToast } from '@/composables/useVesselEvents'
import type {
  AutomationRule,
  CompanionShareOffer,
  PlayerProfile,
  PlayerProfileSettings,
  RuleAction,
  RuleCondition,
  RuleTrigger,
  StudioScreenKind,
} from '@/types/vessel'

const { t } = useI18n()
const { activeTheme, themes } = useTheme()
const {
  studioState,
  activeProfile,
  automationRules,
  playerProfiles,
  automationModalOpen,
  activateProfile,
  saveRules,
  savePlayerProfiles,
  runRuleActions,
} = useStudio()

function handleAutomationKeydown(ev: KeyboardEvent): void {
  if (ev.key === 'Escape' && automationModalOpen.value) {
    ev.stopPropagation()
    automationModalOpen.value = false
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleAutomationKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleAutomationKeydown)
})

const activeModalTab = ref<'rules' | 'profiles'>('rules')

const companionOffer = shallowRef<CompanionShareOffer | null>(null)
const importInputRef = ref<HTMLInputElement | null>(null)

// Multi-trigger, condition & chained-action builder state
const ruleName = ref('Özel Akıllı Kestirme')
const triggerType = ref<RuleTrigger['type']>('playback_start')
const triggerTime = ref('22:00')
const triggerScreen = ref<StudioScreenKind>('live_tv')
const triggerFullscreen = ref(true)

const conditionLogic = ref<'all' | 'any'>('all')
const draftConditions = ref<RuleCondition[]>([])
const nextCondType = ref<RuleCondition['type']>('media_type_is')
const condStartHhmm = ref('22:00')
const condEndHhmm = ref('07:00')
const condMediaType = ref('anime')
const condSubsEnabled = ref(true)
const condLang = ref('tr')
const condPluginId = ref('')

function appendDraftCondition(): void {
  let built: RuleCondition
  switch (nextCondType.value) {
    case 'time_between':
      built = { type: 'time_between', startHhmm: condStartHhmm.value, endHhmm: condEndHhmm.value }
      break
    case 'media_type_is':
      built = { type: 'media_type_is', mediaType: condMediaType.value }
      break
    case 'subtitles_enabled':
      built = { type: 'subtitles_enabled', enabled: condSubsEnabled.value }
      break
    case 'content_language':
      built = { type: 'content_language', language: condLang.value }
      break
    case 'audio_language':
      built = { type: 'audio_language', language: condLang.value }
      break
    case 'subtitle_language':
      built = { type: 'subtitle_language', language: condLang.value }
      break
    case 'plugin_is':
      built = { type: 'plugin_is', pluginId: condPluginId.value.trim() || 'anthology-plus' }
      break
    default:
      built = { type: 'media_type_is', mediaType: condMediaType.value }
  }
  draftConditions.value = [...draftConditions.value, built]
}

function removeDraftCondition(idx: number): void {
  draftConditions.value = draftConditions.value.filter((_, i) => i !== idx)
}

function describeCondition(c: RuleCondition): string {
  switch (c.type) {
    case 'media_type_is':
      return `Tür: ${c.mediaType}`
    case 'plugin_is':
      return `Kaynak: ${c.pluginId}`
    case 'subtitles_enabled':
      return `Altyazı: ${c.enabled ? 'Açık' : 'Kapalı'}`
    case 'content_language':
      return `İçerik Dili: ${c.language}`
    case 'audio_language':
      return `Ses Dili: ${c.language}`
    case 'subtitle_language':
      return `Altyazı Dili: ${c.language}`
    case 'time_between':
      return `Saat: ${c.startHhmm}-${c.endHhmm}`
    default:
      return c.type
  }
}

const draftActions = ref<RuleAction[]>([
  { type: 'set_brightness', percent: 50 },
])

// Next action to append to chain
const nextActionType = ref<RuleAction['type']>('set_brightness')
const actProfileId = ref('cinema_minimal')
const actThemeId = ref('catppuccin-mocha')
const actScreen = ref<StudioScreenKind>('home')
const actTabsEnabled = ref(true)
const actNotifyText = ref('Kestirme çalıştırıldı')
const actBrightness = ref(50)
const actVolume = ref(60)
const actSpeed = ref(1.25)
const actAspect = ref('fit')
const actSubsOn = ref(true)
const SUBTITLE_SOURCES = [
  'OpenSubtitles',
  'SubDL',
  'SubSource',
  'TurkceAltyazi',
  'YIFY',
  'Addic7ed',
  'TVSubtitles',
  'Kitsunekko',
] as const

const subtitlesContainerEnabled = ref(false)
onMounted(async () => {
  try {
    const plugins = await vesselApi.listPlugins()
    subtitlesContainerEnabled.value = plugins.some((p) => p.manifest.id === 'subtitles-container' && p.enabled)
  } catch {
    subtitlesContainerEnabled.value = false
  }
})

const actSubSize = ref(34)
const actLang = ref('tr')
const actSubSource = ref<string>('OpenSubtitles')
const actPlayerProfileId = ref('')

// Player Profiles editor state
const profName = ref('Anime Profili')
const profLogic = ref<'all' | 'any'>('all')
const profMediaType = ref('anime')
const profBrightness = ref<number | null>(null)
const profVolume = ref<number | null>(null)
const profSpeed = ref<number | null>(null)
const profAspect = ref<string>('')
const profAudioLang = ref<string>('ja')
const profSubLang = ref<string>('tr')
const profSubSource = ref<string>('')

function saveNewPlayerProfile(): void {
  const settings: PlayerProfileSettings = {}
  if (profBrightness.value !== null) settings.brightnessPercent = profBrightness.value
  if (profVolume.value !== null) settings.volumePercent = profVolume.value
  if (profSpeed.value !== null) settings.playbackSpeed = profSpeed.value
  if (profAspect.value) settings.aspectMode = profAspect.value
  if (profAudioLang.value) settings.preferredAudioLanguage = profAudioLang.value
  if (profSubLang.value) settings.preferredSubtitleLanguage = profSubLang.value
  if (subtitlesContainerEnabled.value && profSubSource.value) settings.preferredSubtitleSource = profSubSource.value
  const prof: PlayerProfile = {
    id: `prof-${Date.now()}`,
    name: profName.value.trim() || 'Oynatıcı Profili',
    enabled: true,
    conditionLogic: profLogic.value,
    conditions: profMediaType.value ? [{ type: 'media_type_is', mediaType: profMediaType.value }] : [],
    settings,
  }
  void savePlayerProfiles([...playerProfiles.value, prof])
  pushToast('info', `Profil kaydedildi: ${prof.name}`)
}

function addPlayerProfilePreset(kind: 'anime' | 'night' | 'live'): void {
  const presets: Record<typeof kind, PlayerProfile> = {
    anime: {
      id: `prof-${Date.now()}`,
      name: 'Anime Profili',
      enabled: true,
      conditionLogic: 'all',
      conditions: [{ type: 'media_type_is', mediaType: 'anime' }],
      settings: { subtitlesEnabled: true, preferredAudioLanguage: 'ja', preferredSubtitleLanguage: 'tr', subtitleFontSizePx: 34, subtitleBold: true },
    },
    night: {
      id: `prof-${Date.now()}`,
      name: 'Gece Sineması',
      enabled: true,
      conditionLogic: 'all',
      conditions: [{ type: 'time_between', startHhmm: '22:00', endHhmm: '07:00' }],
      settings: { brightnessPercent: -45, useDeviceBrightness: false, volumePercent: 40 },
    },
    live: {
      id: `prof-${Date.now()}`,
      name: 'Canlı TV Profili',
      enabled: true,
      conditionLogic: 'all',
      conditions: [{ type: 'media_type_is', mediaType: 'live' }],
      settings: { aspectMode: 'fill', subtitlesEnabled: false },
    },
  }
  void savePlayerProfiles([...playerProfiles.value, presets[kind]])
  pushToast('info', `Profil eklendi: ${presets[kind].name}`)
}

function movePlayerProfile(idx: number, delta: number): void {
  const target = idx + delta
  if (target < 0 || target >= playerProfiles.value.length) return
  const next = [...playerProfiles.value]
  const [item] = next.splice(idx, 1)
  if (!item) return
  next.splice(target, 0, item)
  void savePlayerProfiles(next)
}

function togglePlayerProfile(id: string): void {
  void savePlayerProfiles(playerProfiles.value.map((p) => (p.id === id ? { ...p, enabled: !p.enabled } : p)))
}

function removePlayerProfile(id: string): void {
  void savePlayerProfiles(playerProfiles.value.filter((p) => p.id !== id))
}

function appendDraftAction(): void {
  let built: RuleAction
  switch (nextActionType.value) {
    case 'set_brightness':
      built = { type: 'set_brightness', percent: actBrightness.value }
      break
    case 'set_volume':
      built = { type: 'set_volume', percent: actVolume.value }
      break
    case 'set_playback_speed':
      built = { type: 'set_playback_speed', speed: actSpeed.value }
      break
    case 'set_aspect_mode':
      built = { type: 'set_aspect_mode', mode: actAspect.value }
      break
    case 'set_subtitles_enabled':
      built = { type: 'set_subtitles_enabled', enabled: actSubsOn.value }
      break
    case 'set_subtitle_size':
      built = { type: 'set_subtitle_size', fontSizePx: actSubSize.value, bold: true }
      break
    case 'set_subtitle_language':
      built = { type: 'set_subtitle_language', language: actLang.value }
      break
    case 'set_subtitle_source':
      built = { type: 'set_subtitle_source', source: actSubSource.value }
      break
    case 'set_audio_language':
      built = { type: 'set_audio_language', language: actLang.value }
      break
    case 'apply_player_profile':
      built = { type: 'apply_player_profile', profileId: actPlayerProfileId.value || playerProfiles.value[0]?.id || '' }
      break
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
      built = { type: 'set_brightness', percent: actBrightness.value }
  }
  draftActions.value = [...draftActions.value, built]
}

function removeDraftAction(idx: number): void {
  draftActions.value = draftActions.value.filter((_, i) => i !== idx)
}

function describeAction(act: RuleAction): string {
  switch (act.type) {
    case 'set_brightness':
      return `Parlaklık: ${act.percent}%`
    case 'set_volume':
      return `Ses: ${act.percent}%`
    case 'set_playback_speed':
      return `Hız: ${act.speed}x`
    case 'set_aspect_mode':
      return `Oran: ${act.mode}`
    case 'set_subtitles_enabled':
      return `Altyazı: ${act.enabled ? 'Açık' : 'Kapalı'}`
    case 'set_subtitle_size':
      return `Altyazı Boyutu: ${act.fontSizePx}px`
    case 'set_subtitle_language':
      return `Altyazı Dili: ${act.language}`
    case 'set_subtitle_source':
      return `Altyazı Kaynağı: ${act.source}`
    case 'set_audio_language':
      return `Ses Dili: ${act.language}`
    case 'apply_player_profile':
      return `Oynatıcı Profili: ${playerProfiles.value.find((p) => p.id === act.profileId)?.name ?? act.profileId}`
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
  const rule: AutomationRule = {
    id: `rule-${Date.now()}`,
    name: ruleName.value.trim() || 'Akıllı Kestirme',
    enabled: true,
    trigger: buildTrigger(),
    conditionLogic: conditionLogic.value,
    conditions: [...draftConditions.value],
    actions: [...draftActions.value],
  }
  void saveRules([...automationRules.value, rule])
  draftConditions.value = []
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
      name: t('automation.recipe_anime'),
      enabled: true,
      trigger: { type: 'playback_start' },
      conditionLogic: 'all',
      conditions: [{ type: 'media_type_is', mediaType: 'anime' }],
      actions: [
        { type: 'set_audio_language', language: 'ja' },
        { type: 'set_subtitles_enabled', enabled: true },
      ],
    },
    arc: {
      id: `rule-${Date.now()}`,
      name: t('automation.recipe_cinema_oled'),
      enabled: true,
      trigger: { type: 'time_schedule', timeHhmm: '22:00', days: [] },
      conditionLogic: 'all',
      conditions: [],
      actions: [
        { type: 'apply_theme', themeId: 'amoled-black' },
      ],
    },
  }
  void saveRules([...automationRules.value, templates[kind]])
  pushToast('info', `${templates[kind].name}`)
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
  await runRuleActions(rule)
  pushToast('info', `${rule.name}`)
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
              <strong>Kestirmeler, Otomasyon &amp; TV Eşitleme</strong>
            </div>
            <button type="button" class="v-btn v-btn-sm" @click="automationModalOpen = false">
              <X :size="14" /> Kapat
            </button>
          </div>

          <section class="am-section">
            <strong>Düzen Dışa/İçe Aktarım &amp; TV Eşitleme</strong>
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

          <div class="am-presets">
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': activeModalTab === 'rules' }"
              @click="activeModalTab = 'rules'"
            >
              Kestirmeler ({{ automationRules.length }})
            </button>
            <button
              type="button"
              class="v-btn v-btn-sm"
              :class="{ 'v-btn-primary': activeModalTab === 'profiles' }"
              @click="activeModalTab = 'profiles'"
            >
              Oynatıcı Profilleri ({{ playerProfiles.length }})
            </button>
          </div>

          <section v-if="activeModalTab === 'profiles'" class="am-section">
            <div class="am-head">
              <strong>Oynatıcı Profilleri (Oturum Bazlı · Üstteki Eşleşen Kazanır)</strong>
            </div>
            <div class="am-presets">
              <span class="v-muted" style="font-size: 0.76rem">Hazır Profiller:</span>
              <button type="button" class="v-btn v-btn-sm" @click="addPlayerProfilePreset('anime')">+ Anime Profili</button>
              <button type="button" class="v-btn v-btn-sm" @click="addPlayerProfilePreset('night')">+ Gece Sineması</button>
              <button type="button" class="v-btn v-btn-sm" @click="addPlayerProfilePreset('live')">+ Canlı TV Profili</button>
            </div>
            <div class="am-builder-grid">
              <div class="am-presets">
                <input v-model="profName" type="text" class="v-input" style="flex: 1 1 160px" placeholder="Profil adı (ör. Anime Profili)" />
                <select v-model="profMediaType" class="v-select">
                  <option value="">Her içerik</option>
                  <option value="anime">Anime</option>
                  <option value="movie">Film</option>
                  <option value="series">Dizi</option>
                  <option value="live">Canlı</option>
                </select>
                <select v-model="profAspect" class="v-select">
                  <option value="">Oran: Varsayılan</option>
                  <option value="fit">Sığdır</option>
                  <option value="fill">Doldur</option>
                  <option value="zoom">Yakınlaştır</option>
                </select>
                <select v-model="profAudioLang" class="v-select">
                  <option value="">Ses: Varsayılan</option>
                  <option value="tr">Ses: Türkçe</option>
                  <option value="en">Ses: English</option>
                  <option value="ja">Ses: 日本語</option>
                  <option value="orig">Ses: Orijinal</option>
                </select>
                <select v-model="profSubLang" class="v-select">
                  <option value="">Altyazı: Varsayılan</option>
                  <option value="tr">Altyazı: Türkçe</option>
                  <option value="en">Altyazı: English</option>
                </select>
                <select v-if="subtitlesContainerEnabled" v-model="profSubSource" class="v-select">
                  <option value="">Altyazı Kaynağı: Tümü</option>
                  <option v-for="src in SUBTITLE_SOURCES" :key="src" :value="src">Kaynak: {{ src }}</option>
                </select>
                <button type="button" class="v-btn v-btn-sm v-btn-primary" @click="saveNewPlayerProfile">
                  <Plus :size="13" /> Profil Ekle
                </button>
              </div>
            </div>
            <div class="am-rules">
              <div v-for="(p, idx) in playerProfiles" :key="p.id" class="am-rule-row">
                <label class="rule-left">
                  <input :checked="p.enabled" type="checkbox" @change="togglePlayerProfile(p.id)" />
                  <strong>#{{ idx + 1 }} {{ p.name }}</strong>
                  <span v-if="p.settings.brightnessPercent != null" class="v-badge">Parlaklık {{ p.settings.brightnessPercent }}%</span>
                  <span v-if="p.settings.volumePercent != null" class="v-badge">Ses {{ p.settings.volumePercent }}%</span>
                  <span v-if="p.settings.preferredAudioLanguage" class="v-badge">Ses: {{ p.settings.preferredAudioLanguage }}</span>
                  <span v-if="p.settings.preferredSubtitleLanguage" class="v-badge">Altyazı: {{ p.settings.preferredSubtitleLanguage }}</span>
                  <span v-if="p.settings.preferredSubtitleSource" class="v-badge">Kaynak: {{ p.settings.preferredSubtitleSource }}</span>
                </label>
                <div class="rule-actions">
                  <button v-if="idx > 0" type="button" class="v-btn v-btn-sm" @click="movePlayerProfile(idx, -1)">↑</button>
                  <button v-if="idx < playerProfiles.length - 1" type="button" class="v-btn v-btn-sm" @click="movePlayerProfile(idx, 1)">↓</button>
                  <button type="button" class="v-btn v-btn-sm v-btn-danger" @click="removePlayerProfile(p.id)">
                    <Trash2 :size="12" />
                  </button>
                </div>
              </div>
            </div>
          </section>

          <section v-if="activeModalTab === 'rules'" class="am-section">

            <div class="am-presets">
              <span class="v-muted" style="font-size: 0.76rem">Hızlı Şablonlar:</span>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('night')">+ Gece Sineması</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('playback')">+ Oynatma Odak</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('tv')">+ {{ t('automation.recipe_anime') }}</button>
              <button type="button" class="v-btn v-btn-sm" @click="addQuickTemplate('arc')">+ {{ t('automation.recipe_cinema_oled') }}</button>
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
                <label class="am-lbl">EĞER (Koşullar · {{ draftConditions.length }} eklendi)</label>
                <div class="am-presets">
                  <select v-model="conditionLogic" class="v-select">
                    <option value="all">Tümü (VE)</option>
                    <option value="any">Herhangi biri (VEYA)</option>
                  </select>
                  <select v-model="nextCondType" class="v-select">
                    <option value="media_type_is">İçerik Türü</option>
                    <option value="subtitles_enabled">Altyazılar Açık mı?</option>
                    <option value="content_language">İçerik Dili</option>
                    <option value="audio_language">Ses Dili</option>
                    <option value="subtitle_language">Altyazı Dili</option>
                    <option value="plugin_is">Kaynak / Eklenti</option>
                    <option value="time_between">Saat Aralığı</option>
                  </select>
                  <select v-if="nextCondType === 'media_type_is'" v-model="condMediaType" class="v-select">
                    <option value="movie">Film</option>
                    <option value="series">Dizi</option>
                    <option value="anime">Anime</option>
                    <option value="live">Canlı</option>
                  </select>
                  <select v-if="nextCondType === 'subtitles_enabled'" v-model="condSubsEnabled" class="v-select">
                    <option :value="true">Açık</option>
                    <option :value="false">Kapalı</option>
                  </select>
                  <select v-if="nextCondType === 'content_language' || nextCondType === 'audio_language' || nextCondType === 'subtitle_language'" v-model="condLang" class="v-select">
                    <option value="tr">Türkçe</option>
                    <option value="en">English</option>
                    <option value="ja">日本語</option>
                    <option value="ko">한국어</option>
                    <option value="de">Deutsch</option>
                    <option value="fr">Français</option>
                    <option value="es">Español</option>
                  </select>
                  <input v-if="nextCondType === 'plugin_is'" v-model="condPluginId" type="text" class="v-input" style="max-width: 150px" placeholder="eklenti id" />
                  <template v-if="nextCondType === 'time_between'">
                    <input v-model="condStartHhmm" type="time" class="v-input" style="max-width: 105px" />
                    <span>–</span>
                    <input v-model="condEndHhmm" type="time" class="v-input" style="max-width: 105px" />
                  </template>
                  <button type="button" class="v-btn v-btn-sm" @click="appendDraftCondition">
                    <Plus :size="12" /> Koşul Ekle
                  </button>
                </div>
                <div v-if="draftConditions.length" class="am-presets">
                  <span v-for="(c, cIdx) in draftConditions" :key="cIdx" class="v-badge">
                    {{ describeCondition(c) }}
                    <button type="button" class="badge-x" @click="removeDraftCondition(cIdx)">×</button>
                  </span>
                </div>
              </div>

              <div class="am-row-block">
                <label class="am-lbl">BUNLARI YAP ({{ draftActions.length }} eylem)</label>
                <div class="am-presets">
                  <select v-model="nextActionType" class="v-select">
                    <option value="set_brightness">Parlaklığı Ayarla (-100%..100%)</option>
                    <option value="set_volume">Ses Yüzdesini Ayarla</option>
                    <option value="set_playback_speed">Oynatma Hızı</option>
                    <option value="set_aspect_mode">En-Boy Oranı</option>
                    <option value="set_subtitles_enabled">Altyazı Aç/Kapa</option>
                    <option value="set_subtitle_size">Altyazı Boyutu</option>
                    <option value="set_subtitle_language">Altyazı Dili</option>
                    <option v-if="subtitlesContainerEnabled" value="set_subtitle_source">Şu Kaynaktan Altyazı Seç</option>
                    <option value="set_audio_language">Ses Dili</option>
                    <option value="apply_player_profile">Oynatıcı Profili Uygula</option>
                    <option value="apply_theme">Tema Değiştir</option>
                    <option value="switch_workspace_profile">Çalışma Alanı Profili</option>
                    <option value="toggle_browser_tabs">Sekmeleri Aç / Kapat</option>
                    <option value="navigate_screen">Sayfaya Git</option>
                    <option value="show_notification">Bildirim Göster</option>
                  </select>
                  <template v-if="nextActionType === 'set_brightness'">
                    <input v-model.number="actBrightness" type="range" min="-100" max="100" style="width: 120px" />
                    <span class="v-badge">{{ actBrightness }}%</span>
                  </template>
                  <template v-if="nextActionType === 'set_volume'">
                    <input v-model.number="actVolume" type="range" min="0" max="100" style="width: 120px" />
                    <span class="v-badge">{{ actVolume }}%</span>
                  </template>
                  <select v-if="nextActionType === 'set_playback_speed'" v-model.number="actSpeed" class="v-select">
                    <option :value="0.5">0.5x</option>
                    <option :value="0.75">0.75x</option>
                    <option :value="1">1.0x</option>
                    <option :value="1.25">1.25x</option>
                    <option :value="1.5">1.5x</option>
                    <option :value="2">2.0x</option>
                  </select>
                  <select v-if="nextActionType === 'set_aspect_mode'" v-model="actAspect" class="v-select">
                    <option value="fit">Sığdır</option>
                    <option value="fill">Doldur</option>
                    <option value="zoom">Yakınlaştır</option>
                  </select>
                  <select v-if="nextActionType === 'set_subtitles_enabled'" v-model="actSubsOn" class="v-select">
                    <option :value="true">Açık</option>
                    <option :value="false">Kapalı</option>
                  </select>
                  <input v-if="nextActionType === 'set_subtitle_size'" v-model.number="actSubSize" type="number" min="16" max="52" class="v-input" style="max-width: 80px" />
                  <select v-if="nextActionType === 'set_subtitle_language' || nextActionType === 'set_audio_language'" v-model="actLang" class="v-select">
                    <option value="tr">Türkçe</option>
                    <option value="en">English</option>
                    <option value="ja">日本語</option>
                    <option value="orig">Orijinal</option>
                  </select>
                  <select v-if="nextActionType === 'set_subtitle_source'" v-model="actSubSource" class="v-select">
                    <option v-for="src in SUBTITLE_SOURCES" :key="src" :value="src">{{ src }}</option>
                  </select>
                  <select v-if="nextActionType === 'apply_player_profile'" v-model="actPlayerProfileId" class="v-select">
                    <option v-for="prof in playerProfiles" :key="prof.id" :value="prof.id">{{ prof.name }}</option>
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
