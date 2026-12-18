import { defineConfig, passthroughImageService } from 'astro/config';
import vercel from '@astrojs/vercel';
import vue from '@astrojs/vue';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  site: process.env.PUBLIC_SITE_URL || 'https://vesselweb.vercel.app',
  output: 'server',
  adapter: vercel({
    webAnalytics: { enabled: false },
  }),
  image: {
    service: passthroughImageService(),
  },
  integrations: [vue()],
  vite: {
    plugins: [tailwindcss()],
  },
});
