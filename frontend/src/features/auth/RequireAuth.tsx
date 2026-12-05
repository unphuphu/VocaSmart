import { Navigate, Outlet, useLocation, useSearchParams } from 'react-router'

import { FullPageError, FullPageLoading } from '@/app/FullPageStatus'
import { useMe } from '@/features/auth/hooks'
import { safeNext } from '@/features/auth/safeNext'
import { ApiError } from '@/lib/api/client'

function isUnauthenticated(error: unknown): boolean {
  return error instanceof ApiError && error.status === 401
}

/** Bọc mọi trang cần đăng nhập: chưa đăng nhập ⇒ `/login?next=...` (kiến trúc mục 9.2, PRD AC 1). */
export function RequireAuth() {
  const me = useMe()
  const location = useLocation()

  if (me.isPending) {
    return <FullPageLoading />
  }
  if (me.isError) {
    if (isUnauthenticated(me.error)) {
      const current = `${location.pathname}${location.search}`
      return <Navigate to={current === '/' ? '/login' : `/login?next=${encodeURIComponent(current)}`} replace />
    }
    return <FullPageError error={me.error} onRetry={() => void me.refetch()} />
  }
  return <Outlet />
}

/**
 * Trang Đăng nhập/Đăng ký: đã đăng nhập thì về `next` (mặc định `/`). Đăng nhập xong cache `me` có dữ liệu nên
 * nhánh này cũng là nơi chuyển trang. Lỗi khác 401 vẫn cho hiện form (form tự báo lỗi khi gửi).
 */
export function GuestOnly() {
  const me = useMe()
  const [params] = useSearchParams()

  if (me.isPending) {
    return <FullPageLoading />
  }
  if (me.isSuccess) {
    return <Navigate to={safeNext(params.get('next'))} replace />
  }
  return <Outlet />
}
