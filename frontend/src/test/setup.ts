import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'

import { server } from '@/test/server'

// Cả bộ test chạy song song trong jsdom khá chậm; 1 giây mặc định của findBy/waitFor dễ hụt trên máy CI yếu.
configure({ asyncUtilTimeout: 5000 })

function clearCookies() {
  for (const part of document.cookie.split(';')) {
    const name = part.split('=')[0]?.trim()
    if (name) {
      document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`
    }
  }
}

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => {
  server.resetHandlers()
  cleanup()
  clearCookies()
  // Chế độ tối (features/settings/theme.ts) ghi lên <html> và localStorage; dọn để test sau không bị ảnh hưởng.
  document.documentElement.classList.remove('dark')
  localStorage.clear()
})
afterAll(() => server.close())
