import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    strictPort: true,
    watch: { ignored: ['**/work/android-avd.local/**', '**/android/**/build/**'] },
    // Custom deny rules replace Vite's defaults. Keep those protections as well.
    fs: {
      deny: [
        '.env', '.env.*', '*.{crt,pem,key,p12,pfx,cer,der}', '.npmrc', '.yarnrc.yml', '**/.git/**',
        '**/backend/config/**', '**/work/android-avd.local/**',
      ],
    },
    proxy: { '/api': { target: 'http://localhost:8081', changeOrigin: true } },
  },
  preview: {
    port: 4173,
    strictPort: true,
    proxy: { '/api': { target: 'http://localhost:8081', changeOrigin: true } },
  },
})
