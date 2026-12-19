import { defineComponent } from 'vue'
import { createRouter, createWebHashHistory } from 'vue-router'

// PlayerView is mounted in App.vue only while active (or in mini-player mode)
// so leaving playback cleanly unmounts it unless mini-player is running.
const PersistentPlayerPlaceholder = defineComponent({
  name: 'PersistentPlayerPlaceholder',
  render: () => null,
})

const scrollPositions = new Map<string, number>()

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
    { path: '/discover', name: 'discover', component: () => import('@/views/DiscoverView.vue') },
    { path: '/search', name: 'search', component: () => import('@/views/SearchView.vue') },
    {
      path: '/details/:pluginId/:nativeId',
      name: 'details',
      component: () => import('@/views/DetailsView.vue'),
      props: true,
    },
    {
      path: '/watch/:pluginId/:nativeId',
      name: 'player',
      component: PersistentPlayerPlaceholder,
      props: true,
    },
    { path: '/library', name: 'library', component: () => import('@/views/LibraryView.vue') },
    { path: '/iptv', name: 'iptv', component: () => import('@/views/IptvView.vue') },
    { path: '/downloads', name: 'downloads', component: () => import('@/views/DownloadsView.vue') },
    { path: '/extensions', name: 'extensions', component: () => import('@/views/ExtensionsView.vue') },
    { path: '/settings', name: 'settings', component: () => import('@/views/SettingsView.vue') },
  ],
})

// Save and restore scroll position on the `.shell-main` scroll container so
// navigating back from Details returns Home / Search / Library to where you were.
router.beforeEach((_to, from) => {
  const mainEl = typeof document !== 'undefined' ? document.getElementById('main-content') : null
  if (mainEl && from.fullPath) {
    scrollPositions.set(from.fullPath, mainEl.scrollTop)
  }
})

router.afterEach((to) => {
  if (typeof window === 'undefined') return
  const savedTop = to.name === 'details' ? 0 : (scrollPositions.get(to.fullPath) ?? 0)
  window.requestAnimationFrame(() => {
    window.requestAnimationFrame(() => {
      const mainEl = document.getElementById('main-content')
      if (mainEl) mainEl.scrollTop = savedTop
    })
  })
})
