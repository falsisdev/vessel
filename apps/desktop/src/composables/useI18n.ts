import { ref, shallowRef } from 'vue'
import enLocale from '@locales/en.json'
import { isTauriRuntime, vesselApi } from '@/api/vessel'
import { safeJsonParse } from '@/utils/safeJson'

type NestedDict = Record<string, unknown>

const LOCALE_LOADERS: Record<string, () => Promise<{ default: NestedDict }>> = {
  en: async () => ({ default: enLocale }),
  tr: () => import('@locales/tr.json'),
  es: () => import('@locales/es.json'),
  de: () => import('@locales/de.json'),
  fr: () => import('@locales/fr.json'),
  it: () => import('@locales/it.json'),
  ru: () => import('@locales/ru.json'),
  ja: () => import('@locales/ja.json'),
  pt: () => import('@locales/pt.json'),
  zh: () => import('@locales/zh.json'),
  ar: () => import('@locales/ar.json'),
  fa: () => import('@locales/fa.json'),
}

const loadedCache = new Map<string, NestedDict>([['en', enLocale]])

async function loadBundledLocale(code: string): Promise<NestedDict | null> {
  if (loadedCache.has(code)) return loadedCache.get(code) ?? null
  const loader = LOCALE_LOADERS[code]
  if (!loader) return null
  try {
    const mod = await loader()
    loadedCache.set(code, mod.default)
    return mod.default
  } catch {
    return null
  }
}

function detectInitialLocale(): string {
  if (typeof localStorage !== 'undefined') {
    const saved = localStorage.getItem('vessel_locale')
    if (saved) return saved
  }
  if (typeof navigator !== 'undefined' && navigator.language) {
    const code = navigator.language.toLowerCase().split(/[-_]/)[0] || 'en'
    if (code in LOCALE_LOADERS) return code
  }
  return 'en'
}

const initialLang = detectInitialLocale()
const currentLang = shallowRef<string>(initialLang)
const availableLocales = ref<string[]>(Object.keys(LOCALE_LOADERS))
const customDict = ref<NestedDict | null>(null)
if (initialLang !== 'en') {
  void loadBundledLocale(initialLang).then((dict) => {
    if (dict && currentLang.value === initialLang && !customDict.value) {
      customDict.value = dict
    }
  })
}

function lookupPath(source: NestedDict | null, dottedKey: string): string | null {
  if (!source) return null
  if (dottedKey in source && typeof source[dottedKey] === 'string') {
    return source[dottedKey] as string
  }
  const parts = dottedKey.split('.')
  let cur: unknown = source
  for (const part of parts) {
    if (cur && typeof cur === 'object' && part in (cur as NestedDict)) {
      cur = (cur as NestedDict)[part]
    } else {
      return null
    }
  }
  return typeof cur === 'string' ? cur : null
}

function applyDocumentLang(lang: string): void {
  if (typeof document === 'undefined') return
  document.documentElement.lang = lang
  document.documentElement.dir = lang === 'ar' || lang === 'fa' ? 'rtl' : 'ltr'
}

applyDocumentLang(initialLang)

export function useI18n() {
  function t(
    key: string,
    params?: Record<string, string | number | null | undefined>,
  ): string {
    let text = lookupPath(customDict.value, key) ?? lookupPath(enLocale, key) ?? key
    if (params) {
      for (const [name, value] of Object.entries(params)) {
        text = text.replaceAll(`{${name}}`, value == null ? '' : String(value))
      }
    }
    return text
  }

  function getLocaleLabel(code: string): string {
    const key = `languages.${code}`
    const translated = lookupPath(customDict.value, key) ?? lookupPath(enLocale, key)
    if (translated) return translated
    try {
      if (typeof Intl !== 'undefined' && 'DisplayNames' in Intl) {
        const dn = new Intl.DisplayNames([currentLang.value, 'en'], { type: 'language' })
        const name = dn.of(code)
        if (name) return name.charAt(0).toUpperCase() + name.slice(1)
      }
    } catch {
      // Fallback to raw code if custom tag isn't valid BCP-47
    }
    return code
  }

  async function refreshLocales(): Promise<void> {
    const bundled = Object.keys(LOCALE_LOADERS)
    if (!isTauriRuntime()) {
      availableLocales.value = bundled
      return
    }
    try {
      const persisted = await vesselApi.getAppSetting('app_setting:locale')
      if (persisted) {
        const clean = safeJsonParse<string>(persisted, '')
        if (clean && clean !== currentLang.value) {
          currentLang.value = clean
          applyDocumentLang(clean)
          if (typeof localStorage !== 'undefined') {
            localStorage.setItem('vessel_locale', clean)
          }
          if (clean !== 'en') {
            const loaded = await loadBundledLocale(clean)
            if (loaded && currentLang.value === clean) {
              customDict.value = loaded
            }
          }
        }
      }
    } catch {
      // Non-fatal
    }
    const extra = await vesselApi.listCustomLocales()
    availableLocales.value = Array.from(new Set([...bundled, ...extra]))
  }

  async function setLocale(lang: string): Promise<void> {
    currentLang.value = lang
    applyDocumentLang(lang)
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem('vessel_locale', lang)
    }
    if (isTauriRuntime()) {
      void vesselApi.setAppSetting('app_setting:locale', JSON.stringify(lang)).catch(() => {})
    }
    const bundled = lang === 'en' ? null : await loadBundledLocale(lang)
    if (!isTauriRuntime()) {
      customDict.value = lang === 'en' ? null : bundled
      return
    }
    const custom = lang === 'en' ? null : await vesselApi.loadCustomLocale(lang)
    customDict.value = custom ?? (lang === 'en' ? null : bundled)
  }

  return {
    currentLang,
    availableLocales,
    t,
    getLocaleLabel,
    refreshLocales,
    setLocale,
  }
}
