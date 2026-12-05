import { Link } from 'react-router'

import type { CategorySummary } from '@/features/vocabulary/api'
import { dueLabel } from '@/features/vocabulary/categoryStatus'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { cn } from '@/lib/utils'

/** Thẻ danh mục ở cột trái (categories.html, `.cat-item`). Là liên kết vì chọn danh mục đổi URL. */
export function CategoryListItem({ category, selected }: { category: CategorySummary; selected: boolean }) {
  return (
    <Link
      to={`/categories/${category.id}`}
      aria-current={selected ? 'page' : undefined}
      className={cn(
        'flex flex-col gap-2 rounded-lg bg-surface-container-lowest p-4 text-left transition-colors duration-state-change',
        selected ? 'border-2 border-primary shadow-xs' : 'border border-outline-variant/70 hover:border-primary',
      )}
    >
      <span className="flex w-full items-center justify-between gap-2">
        <span
          className={cn('min-w-0 truncate font-title text-title-md', selected ? 'text-primary' : 'text-on-surface')}
        >
          {category.name}
        </span>
        <span
          className={cn(
            'shrink-0 font-mono text-mono-md tabular-nums',
            selected ? 'text-primary' : 'text-on-surface-variant',
          )}
        >
          {m.categories.words(category.wordCount)}
        </span>
      </span>
      <span className="flex w-full items-center justify-between gap-2 font-body text-label-sm text-on-surface-variant">
        <span>{dueLabel(category)}</span>
        <span className="font-label">{m.categories.masteredPercent(category.masteredPercent)}</span>
      </span>
    </Link>
  )
}
