import { Outlet } from 'react-router'

import { layoutMessages as m } from '@/app/layout/messages'
import { Sidebar } from '@/app/layout/Sidebar'
import { Toaster } from '@/components/shared/Toaster'
import { useMe } from '@/features/auth/hooks'
import { useThemeSync } from '@/features/settings/theme'

/**
 * Khung của mọi trang sau đăng nhập: Sidebar + cột nội dung. Nằm dưới RequireAuth nên `me` đã có dữ liệu.
 * Giao diện sáng/tối đồng bộ theo `me.theme` (đăng nhập trên máy khác vẫn đúng cài đặt đã lưu).
 * Liên kết "Bỏ qua, đến nội dung chính" là điểm Tab đầu tiên, chỉ hiện khi được focus, giúp người dùng bàn phím khỏi
 * phải đi qua Sidebar ở mỗi trang (WCAG 2.4.1).
 */
const MAIN_ID = 'main-content'

export function AppShell() {
  const me = useMe()
  useThemeSync(me.data?.theme)
  if (!me.data) {
    return null
  }
  return (
    <div className="flex min-h-screen bg-surface">
      <a
        href={`#${MAIN_ID}`}
        onClick={(event) => {
          event.preventDefault()
          document.getElementById(MAIN_ID)?.focus()
        }}
        className="fixed top-4 left-4 z-50 -translate-y-[200%] rounded-full bg-primary px-5 py-2.5 font-label text-label-lg text-on-primary shadow-md focus:translate-y-0"
      >
        {m.skipToContent}
      </a>
      <Sidebar me={me.data} />
      <main id={MAIN_ID} tabIndex={-1} className="flex min-w-0 flex-1 flex-col outline-none">
        <Outlet />
      </main>
      <Toaster />
    </div>
  )
}
