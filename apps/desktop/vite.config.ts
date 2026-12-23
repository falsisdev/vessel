import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  clearScreen: false,
  server: {
    port: 1420,
    strictPort: true,
    fs: {
      allow: ['..', '../..'],
    },
  },
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
      '@locales': fileURLToPath(new URL('../../locales', import.meta.url)),
    },
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) return undefined
          if (id.includes('/hls.js/')) return 'vendor-hls'
          if (id.includes('/mpegts.js/')) return 'vendor-mpegts'
          if (id.includes('/lucide-vue-next/')) return 'vendor-icons'
          if (id.includes('/vue/') || id.includes('/vue-router/') || id.includes('/@vue/')) {
            return 'vendor-vue'
          }
          if (id.includes('/@tauri-apps/')) return 'vendor-tauri'
          return undefined
        },
      },
    },
  },
})
