import { Outlet } from 'react-router'

import { Sidebar } from '@/app/layout/Sidebar'
import { Toaster } from '@/components/shared/Toaster'
import { useMe } from '@/features/auth/hooks'
import { useThemeSync } from '@/features/settings/theme'

/**
 * Khung của mọi trang sau đăng nhập: Sidebar + cột nội dung. Nằm dưới RequireAuth nên `me` đã có dữ liệu.
 * Giao diện sáng/tối đồng bộ theo `me.theme` (đăng nhập trên máy khác vẫn đúng cài đặt đã lưu).
 */
export function AppShell() {
  const me = useMe()
  useThemeSync(me.data?.theme)
  if (!me.data) {
    return null
  }
  return (
    <div className="flex min-h-screen bg-surface">
      <Sidebar me={me.data} />
      <main className="flex min-w-0 flex-1 flex-col">
        <Outlet />
      </main>
      <Toaster />
    </div>
  )
}
