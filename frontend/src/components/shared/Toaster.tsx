import { useEffect, useSyncExternalStore } from 'react'

import { sharedMessages } from '@/components/shared/messages'
import { clearToasts, dismissToast, getToasts, subscribeToasts, type ToastItem } from '@/components/shared/toast'

const DURATION_MS = 5000

/**
 * Vùng `aria-live="polite"` luôn có sẵn (không dùng `role="status"` để khỏi trùng vùng trạng thái của trang) để trình đọc màn hình đọc toast mới. Mỗi toast tự ẩn sau 5 giây và có nút đóng.
 */
export function Toaster() {
  const current = useSyncExternalStore(subscribeToasts, getToasts)
  // Toaster gỡ khỏi cây (đăng xuất, đổi test) thì bỏ các toast còn treo.
  useEffect(() => clearToasts, [])

  return (
    <div
      aria-live="polite"
      aria-relevant="additions"
      className="pointer-events-none fixed right-6 bottom-6 z-50 flex w-96 max-w-[calc(100vw-3rem)] flex-col gap-3"
    >
      {current.map((item) => (
        <Toast key={item.id} item={item} />
      ))}
    </div>
  )
}

function Toast({ item }: { item: ToastItem }) {
  useEffect(() => {
    const timer = window.setTimeout(() => dismissToast(item.id), DURATION_MS)
    return () => window.clearTimeout(timer)
  }, [item.id])

  return (
    <div className="pointer-events-auto flex items-center gap-3 rounded-lg border border-outline-variant/70 bg-surface-container-lowest px-4 py-3 text-on-surface shadow-md">
      <span className="material-symbols-outlined text-[20px] text-primary" aria-hidden="true">
        check_circle
      </span>
      <p className="min-w-0 flex-1 font-label text-label-lg break-words">{item.message}</p>
      <button
        type="button"
        aria-label={sharedMessages.closeToast}
        onClick={() => dismissToast(item.id)}
        className="inline-flex size-8 shrink-0 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      >
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          close
        </span>
      </button>
    </div>
  )
}
