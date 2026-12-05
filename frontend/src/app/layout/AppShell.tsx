import { Outlet } from 'react-router'

import { Sidebar } from '@/app/layout/Sidebar'
import { Toaster } from '@/components/shared/Toaster'
import { useMe } from '@/features/auth/hooks'

/**
 * Khung của mọi trang sau đăng nhập: Sidebar + cột nội dung. Nằm dưới RequireAuth nên `me` đã có dữ liệu.
 */
export function AppShell() {
  const me = useMe()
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
