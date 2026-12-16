import { Link, useSearchParams } from 'react-router'

import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Pagination } from '@/components/shared/Pagination'
import { Skeleton } from '@/components/shared/Skeleton'
import { SpeakButton } from '@/components/shared/SpeakButton'
import { StatusBadge } from '@/components/shared/StatusBadge'
import { WORDS_PAGE_SIZE, type CategorySummary, type Word } from '@/features/vocabulary/api'
import { useWords } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { readWordQuery } from '@/features/vocabulary/wordQuery'

/**
 * Danh sách từ của danh mục đang chọn (categories.html, `#words-container` và `#vocab-pagination`). Trang và từ khóa
 * lấy từ URL (`?q=&page=`) để giữ khi tải lại và dùng được nút quay lại của trình duyệt.
 */
export function WordList({ category }: { category: CategorySummary }) {
  const [searchParams, setSearchParams] = useSearchParams()
  const { q, page } = readWordQuery(searchParams)
  const query = useWords(category.id, page, q)

  const goToPage = (next: number) =>
    setSearchParams((params) => {
      if (next === 0) params.delete('page')
      else params.set('page', String(next + 1))
      return params
    })

  if (query.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <span className="sr-only">{m.words.loading}</span>
        {[0, 1, 2].map((i) => (
          <Skeleton key={i} className="h-16 w-full" />
        ))}
      </div>
    )
  }
  if (query.isError) {
    return <ErrorState error={query.error} onRetry={() => void query.refetch()} />
  }

  const { items, totalItems, totalPages } = query.data
  if (items.length === 0) {
    if (q) {
      return (
        <p className="rounded-lg border border-dashed border-outline-variant px-4 py-8 text-center text-body-md text-on-surface-variant">
          {m.words.noMatch(q)}
        </p>
      )
    }
    return (
      <EmptyState
        icon="note_add"
        title={m.detail.wordsEmptyTitle}
        description={m.detail.wordsEmptyDescription}
        action={
          <Link
            to={`/words/new?categoryId=${category.id}`}
            className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container"
          >
            {m.wordForm.quickOpen}
          </Link>
        }
      />
    )
  }

  const from = page * WORDS_PAGE_SIZE + 1
  const to = from + items.length - 1
  return (
    <>
      <ul aria-label={m.words.listLabel(category.name)} className="flex flex-col divide-y divide-outline-variant/40">
        {items.map((word) => (
          <WordRow key={word.id} word={word} />
        ))}
      </ul>
      <footer
        aria-label={m.words.paginationLabel}
        className="flex flex-wrap items-center justify-between gap-3 border-t border-outline-variant/50 pt-4"
      >
        <span className="font-body text-label-sm text-on-surface-variant tabular-nums">
          {m.words.pageInfo(from, to, totalItems)}
        </span>
        <Pagination page={page} totalPages={totalPages} onChange={goToPage} label={m.words.pageNav} />
      </footer>
    </>
  )
}

function WordRow({ word }: { word: Word }) {
  const meaning = word.partOfSpeech ? `${m.words.partOfSpeech[word.partOfSpeech]} • ${word.meaning}` : word.meaning
  return (
    <li className="flex items-center justify-between gap-3 py-4 first:pt-0 last:pb-0">
      <div className="flex min-w-0 flex-col gap-1">
        <div className="flex flex-wrap items-center gap-2.5">
          <span lang="en" className="font-headline text-title-lg break-words text-on-surface">
            {word.term}
          </span>
          <SpeakButton text={word.term} />
        </div>
        <p className="font-body text-body-md break-words text-on-surface">{meaning}</p>
        {word.example && (
          <p lang="en" className="font-body text-label-sm break-words text-on-surface-variant">
            &ldquo;{word.example}&rdquo;
          </p>
        )}
      </div>
      <div className="flex shrink-0 items-center gap-2">
        {word.dueToday && (
          <span className="inline-flex items-center gap-1 font-label text-label-sm whitespace-nowrap text-primary">
            <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
              today
            </span>
            {m.words.dueToday}
          </span>
        )}
        <WordStatusBadge box={word.box} />
        <Link
          to={`/words/${word.id}/edit`}
          aria-label={m.words.edit(word.term)}
          className="inline-flex size-8 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low"
        >
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            edit
          </span>
        </Link>
      </div>
    </li>
  )
}

/** Trạng thái hiển thị theo hộp Leitner (PRD 4.4): hộp 0 Chưa nhớ, hộp 1–2 Cần ôn, hộp ≥ 3 Đã thuộc. */
export function WordStatusBadge({ box }: { box: number }) {
  if (box >= 3) return <StatusBadge label={m.words.mastered} icon="check_circle" tone="neutral" />
  if (box >= 1) return <StatusBadge label={m.words.needsReview} icon="schedule" tone="attention" />
  return <StatusBadge label={m.words.notRemembered} icon="radio_button_unchecked" tone="muted" />
}
