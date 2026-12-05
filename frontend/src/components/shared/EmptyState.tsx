import type { ReactNode } from 'react'

interface EmptyStateProps {
  icon: string
  title: string
  description?: string
  action?: ReactNode
}

/** Trạng thái trống (kiến trúc mục 9.4: mọi màn hình có trạng thái trống). Stitch chưa có thiết kế, làm theo token. */
export function EmptyState({ icon, title, description, action }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center gap-3 rounded-lg border border-dashed border-outline-variant bg-surface-container-lowest px-6 py-12 text-center">
      {/* Vòng tròn và icon tách hai phần tử: class icon đặt width/height 1em nên không tự căn giữa trong size-12 (UI-05). */}
      <span
        className="flex size-12 items-center justify-center rounded-full bg-secondary-container text-on-secondary-container"
        aria-hidden="true"
      >
        <span className="material-symbols-outlined text-[24px]">{icon}</span>
      </span>
      <h2 className="font-headline text-title-lg text-on-surface">{title}</h2>
      {description && <p className="max-w-md text-body-md text-on-surface-variant">{description}</p>}
      {action && <div className="pt-2">{action}</div>}
    </div>
  )
}
