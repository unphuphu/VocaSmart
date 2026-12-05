import { useIsFetching, useIsMutating } from '@tanstack/react-query'
import { useEffect, useState } from 'react'

import { sharedMessages as m } from '@/components/shared/messages'

export const SLOW_REQUEST_MS = 3000

/**
 * Render Free ngủ sau 15 phút; request đầu tiên có thể chờ gần 1 phút (kiến trúc mục 9.1, 13.3).
 * Hiện thông báo khi còn request chờ quá 3 giây.
 */
export function ServerWakingNotice() {
  const busy = useIsFetching() + useIsMutating() > 0
  return <ServerWakingNoticeView busy={busy} />
}

export function ServerWakingNoticeView({ busy, delayMs = SLOW_REQUEST_MS }: { busy: boolean; delayMs?: number }) {
  const [timedOut, setTimedOut] = useState(false)

  useEffect(() => {
    if (!busy) {
      return
    }
    const timer = setTimeout(() => setTimedOut(true), delayMs)
    return () => {
      clearTimeout(timer)
      setTimedOut(false)
    }
  }, [busy, delayMs])

  const slow = busy && timedOut

  return (
    <div role="status" aria-live="polite" className="pointer-events-none fixed inset-x-0 bottom-6 z-50 flex justify-center">
      {slow && (
        <div className="flex items-center gap-3 rounded-full border border-outline-variant/70 bg-inverse-surface px-5 py-3 text-inverse-on-surface shadow-lg">
          <span className="material-symbols-outlined animate-spin text-[20px]" aria-hidden="true">
            progress_activity
          </span>
          <span className="flex flex-col">
            <span className="font-label text-label-lg">{m.serverWaking}</span>
            <span className="text-label-sm opacity-80">{m.serverWakingHint}</span>
          </span>
        </div>
      )}
    </div>
  )
}
