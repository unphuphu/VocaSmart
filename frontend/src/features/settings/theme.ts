import { useEffect } from 'react'

import type { Theme } from '@/features/settings/api'

/**
 * Chế độ tối (kiến trúc mục 9.3, Q29): class `dark` trên `<html>`, bản sao lựa chọn trong `localStorage` để
 * `public/theme-init.js` đặt class trước khi React chạy, tránh nháy màu. Khóa và cách suy ra phải khớp file đó.
 */
export const THEME_STORAGE_KEY = 'vocasmart-theme'

const DARK_QUERY = '(prefers-color-scheme: dark)'

function systemPrefersDark(): boolean {
  return typeof window.matchMedia === 'function' && window.matchMedia(DARK_QUERY).matches
}

export function isDark(theme: Theme): boolean {
  return theme === 'DARK' || (theme === 'SYSTEM' && systemPrefersDark())
}

/** Áp dụng ngay lên `<html>` và lưu bản sao. */
export function applyTheme(theme: Theme) {
  document.documentElement.classList.toggle('dark', isDark(theme))
  try {
    localStorage.setItem(THEME_STORAGE_KEY, theme)
  } catch {
    // Trình duyệt chặn localStorage (chế độ riêng tư): vẫn áp dụng được, chỉ mất chống nháy lần sau.
  }
}

/** Đồng bộ giao diện với cài đặt đã lưu ở backend; `SYSTEM` thì theo dõi thay đổi của hệ điều hành. */
export function useThemeSync(theme: Theme | undefined) {
  useEffect(() => {
    if (!theme) {
      return
    }
    applyTheme(theme)
    if (theme !== 'SYSTEM' || typeof window.matchMedia !== 'function') {
      return
    }
    const query = window.matchMedia(DARK_QUERY)
    const onChange = () => applyTheme('SYSTEM')
    query.addEventListener('change', onChange)
    return () => query.removeEventListener('change', onChange)
  }, [theme])
}
