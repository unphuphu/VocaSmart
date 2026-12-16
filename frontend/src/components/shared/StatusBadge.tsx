import { cn } from '@/lib/utils'

export type StatusTone = 'attention' | 'neutral' | 'success' | 'muted' | 'error' | 'warning'

const TONES: Record<StatusTone, string> = {
  attention: 'bg-secondary-container text-on-secondary-container',
  neutral: 'bg-surface-container text-on-surface-variant',
  success: 'bg-success/15 text-success',
  muted: 'bg-surface-container-high text-on-surface-variant',
  error: 'bg-error-container text-on-error-container',
  warning: 'bg-tertiary/10 text-tertiary',
}

interface StatusBadgeProps {
  label: string
  icon?: string
  tone?: StatusTone
}

/** Huy hiệu trạng thái có chữ (và icon nếu có), không chỉ dựa vào màu (kiến trúc mục 9.4, 9.6). */
export function StatusBadge({ label, icon, tone = 'neutral' }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-full px-3 py-1 font-label text-label-sm whitespace-nowrap',
        TONES[tone],
      )}
    >
      {icon && (
        <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
          {icon}
        </span>
      )}
      {label}
    </span>
  )
}
