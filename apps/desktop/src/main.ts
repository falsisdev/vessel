import { createApp } from 'vue'
import App from '@/App.vue'
import { pushToast } from '@/composables/useVesselEvents'
import { router } from '@/router'
import '@/assets/main.css'

const app = createApp(App)

let lastGlobalErrorToastAt = 0

function surfaceNonFatalError(source: string, err: unknown): void {
  const rawMsg =
    err instanceof Error
      ? err.message
      : typeof err === 'string'
        ? err
        : 'Unexpected runtime error'
  // Ignore benign Chromium/WebKit ResizeObserver layout notifications.
  if (rawMsg.includes('ResizeObserver loop')) return
  console.error(`[Vessel:${source}]`, err)
  const now = Date.now()
  if (now - lastGlobalErrorToastAt > 2500) {
    lastGlobalErrorToastAt = now
    pushToast('error', rawMsg.slice(0, 180))
  }
}

app.config.errorHandler = (err, _instance, info) => {
  surfaceNonFatalError(`vue:${info || 'render'}`, err)
}

router.onError((err) => {
  surfaceNonFatalError('router', err)
})

if (typeof window !== 'undefined') {
  window.addEventListener('error', (event) => {
    surfaceNonFatalError('window', event.error ?? event.message)
  })
  window.addEventListener('unhandledrejection', (event) => {
    surfaceNonFatalError('promise', event.reason)
    event.preventDefault()
  })
}

app.use(router).mount('#app')
