import type { ReactNode } from 'react'

import { cn } from '@/lib/utils'

interface SettingsCardProps {
  id: string
  title: string
  subtitle: string
  /** `danger` cho vùng xóa tài khoản: viền và tiêu đề màu lỗi. */
  tone?: 'default' | 'danger'
  children: ReactNode
}

/** Thẻ một mục cài đặt, cùng kiểu thẻ form của category-create.html. */
export function SettingsCard({ id, title, subtitle, tone = 'default', children }: SettingsCardProps) {
  const headingId = `${id}-heading`
  return (
    <section
      aria-labelledby={headingId}
      className={cn(
        'flex flex-col gap-6 rounded-lg border bg-surface-container-lowest p-6 shadow-xs',
        tone === 'danger' ? 'border-error/70' : 'border-outline-variant/70',
      )}
    >
      <header className="flex flex-col gap-1 border-b border-outline-variant/50 pb-4">
        <h2
          id={headingId}
          className={cn('font-headline text-title-lg', tone === 'danger' ? 'text-error' : 'text-on-surface')}
        >
          {title}
        </h2>
        <p className="font-body text-body-md text-on-surface-variant">{subtitle}</p>
      </header>
      {children}
    </section>
  )
}

/** Nút chính của form trong thẻ (giống nút "Tạo danh mục"). */
export function CardSubmit({ pending, label, pendingLabel }: { pending: boolean; label: string; pendingLabel: string }) {
  return (
    <div className="flex justify-end border-t border-outline-variant/50 pt-4">
      <button
        type="submit"
        disabled={pending}
        aria-busy={pending || undefined}
        className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container active:scale-[0.98] disabled:opacity-70"
      >
        <span className="font-label text-label-lg">{pending ? pendingLabel : label}</span>
      </button>
    </div>
  )
}
