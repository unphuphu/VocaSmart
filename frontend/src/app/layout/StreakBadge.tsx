import { layoutMessages as m } from '@/app/layout/messages'
import { useMe } from '@/features/auth/hooks'

/**
 * Viên streak trên Topbar (dashboard.html, "Streak Pill"). Số ngày do backend tính trong `GET /auth/me`
 * (kiến trúc mục 7.3); query `me` được làm mới sau khi thêm từ hoặc trả lời câu ôn.
 */
export function StreakBadge() {
  const me = useMe()
  if (!me.data) {
    return null
  }
  return (
    <p
      title={m.streakHint}
      className="inline-flex items-center gap-1.5 rounded-full border border-outline-variant/70 bg-surface-container-lowest px-3.5 py-2"
    >
      <span className="material-symbols-outlined icon-filled text-[18px] text-accent" aria-hidden="true">
        local_fire_department
      </span>
      <span className="sr-only">{m.streakLabel} </span>
      <span className="font-mono text-mono-md tabular-nums text-on-surface">{m.streakDays(me.data.streak ?? 0)}</span>
    </p>
  )
}
