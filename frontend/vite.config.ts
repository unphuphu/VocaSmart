/// <reference types="vitest/config" />
import { fileURLToPath, URL } from 'node:url'

import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  build: {
    // CSP (vercel.json) chỉ cho font từ 'self'; font nhúng dạng data:font bị chặn.
    // Không nhúng font, các loại asset khác giữ mặc định của Vite (undefined).
    assetsInlineLimit: (filePath) => (/\.woff2?$/i.test(filePath) ? false : undefined),
  },
  server: {
    // Giống rewrite /api/* của Vercel (kiến trúc mục 3.2): trình duyệt chỉ thấy một origin.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    testTimeout: 20000,
    css: false,
    restoreMocks: true,
  },
})
