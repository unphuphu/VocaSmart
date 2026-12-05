import { defineConfig, devices } from '@playwright/test'

/**
 * Playwright + axe (kiến trúc mục 12, Task 33). Backend phải chạy sẵn (CI: bước riêng trong job e2e; local: profile dev).
 * Playwright chỉ khởi động Vite, proxy `/api` tới backend qua VITE_API_PROXY_TARGET để trình duyệt thấy một origin
 * như trên Vercel (kiến trúc mục 3.2).
 *
 * - E2E_PORT: cổng Vite cho test (mặc định 5176, tránh Vite dev 5173 đang chạy).
 * - E2E_API_URL: địa chỉ backend (mặc định http://localhost:8080).
 */
const port = Number(process.env.E2E_PORT ?? 5176)
const apiUrl = process.env.E2E_API_URL ?? 'http://localhost:8080'
const baseURL = `http://localhost:${port}`

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  workers: process.env.CI ? 2 : undefined,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  use: {
    baseURL,
    locale: 'vi-VN',
    timezoneId: 'Asia/Ho_Chi_Minh',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      // Ứng dụng chỉ hỗ trợ desktop ≥ 1280px.
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } },
    },
  ],
  webServer: {
    command: `npx vite --port ${port} --strictPort`,
    url: baseURL,
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
    env: { VITE_API_PROXY_TARGET: apiUrl },
  },
})
