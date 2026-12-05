import type { GrammarStatus } from '@/features/grammar/api'
import { grammarMessages as m } from '@/features/grammar/messages'

/**
 * Màu theo grammar-list.html: "Đã học" nền secondary-container, hai trạng thái còn lại nền surface-container.
 * Trạng thái luôn có chữ nên không chỉ dựa vào màu (WCAG 1.4.1).
 *
 * Chuỗi class viết tĩnh, không qua `cn()`, vì `twMerge` mặc định bỏ mất `text-label-sm` khi đi cùng class màu
 * chữ (SPEC-phase3-polish, UI-A).
 */
const TONES: Record<GrammarStatus, string> = {
  NOT_STARTED: 'bg-surface-container text-on-surface',
  REVIEWING: 'bg-surface-container text-on-surface',
  LEARNED: 'bg-secondary-container text-on-secondary-container',
}

interface GrammarStatusBadgeProps {
  status: GrammarStatus
  /** `md`: huy hiệu lớn hơn ở Chi tiết (px-3.5 py-1 theo grammar-detail.html). */
  size?: 'sm' | 'md'
}

export function GrammarStatusBadge({ status, size = 'sm' }: GrammarStatusBadgeProps) {
  const padding = size === 'md' ? 'px-3.5 py-1' : 'px-2.5 py-0.5'
  return (
    <span
      className={`inline-flex shrink-0 items-center whitespace-nowrap rounded-full font-label text-label-sm ${padding} ${TONES[status]}`}
    >
      {m.status[status]}
    </span>
  )
}
