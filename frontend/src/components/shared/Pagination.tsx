import { sharedMessages as m } from '@/components/shared/messages'
import { pageItems } from '@/lib/pagination'
import { cn } from '@/lib/utils'

interface PaginationProps {
  /** Trang hiện tại, đếm từ 0. */
  page: number
  totalPages: number
  onChange: (page: number) => void
  label: string
}

const navButton =
  'inline-flex items-center justify-center gap-1 rounded-full border border-outline-variant/70 bg-surface-container-lowest px-3 py-1.5 font-label text-label-sm text-on-surface transition-colors duration-state-change hover:bg-surface-container-low disabled:pointer-events-none disabled:border-outline-variant/40 disabled:bg-surface-container disabled:text-on-surface-variant'

/** Phân trang theo categories.html (`#vocab-pagination`). */
export function Pagination({ page, totalPages, onChange, label }: PaginationProps) {
  if (totalPages <= 1) return null
  return (
    <nav aria-label={label} className="flex items-center gap-1.5">
      <button type="button" disabled={page === 0} onClick={() => onChange(page - 1)} className={navButton}>
        <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
          chevron_left
        </span>
        <span>{m.previousPage}</span>
      </button>
      {pageItems(page, totalPages).map((p, i) =>
        p === null ? (
          <span key={`gap-${i}`} aria-hidden="true" className="px-1 font-mono text-mono-md text-on-surface-variant">
            …
          </span>
        ) : (
          <button
            key={p}
            type="button"
            aria-label={m.pageNumber(p + 1)}
            aria-current={p === page ? 'page' : undefined}
            onClick={() => onChange(p)}
            className={cn(
              'inline-flex size-8 items-center justify-center rounded-full font-mono text-mono-md tabular-nums transition-colors duration-state-change',
              p === page
                ? 'bg-primary text-on-primary'
                : 'border border-outline-variant/70 bg-surface-container-lowest text-on-surface hover:bg-surface-container-low',
            )}
          >
            {p + 1}
          </button>
        ),
      )}
      <button
        type="button"
        disabled={page >= totalPages - 1}
        onClick={() => onChange(page + 1)}
        className={navButton}
      >
        <span>{m.nextPage}</span>
        <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
          chevron_right
        </span>
      </button>
    </nav>
  )
}
