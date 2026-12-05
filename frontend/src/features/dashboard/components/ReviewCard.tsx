import { useState } from 'react'
import { Link } from 'react-router'

import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { SpeakButton } from '@/components/shared/SpeakButton'
import type { Dashboard, SampleCard } from '@/features/dashboard/api'
import { dashboardMessages, type DashboardMode } from '@/features/dashboard/messages'
import { primaryButton, secondaryButton } from '@/features/dashboard/components/buttonStyles'
import { vocabularyMessages } from '@/features/vocabulary/messages'

const m = dashboardMessages.review
const POS = vocabularyMessages.words.partOfSpeech as Record<string, string>
const MODES: DashboardMode[] = ['flashcard', 'daily', 'weekly', 'random', 'category']

/**
 * Khối "Kiểm tra từ mới" (dashboard.html). Chip chọn chế độ đổi nút chính và dòng mô tả; nút chính mở `/review?mode=`
 * theo chế độ, *Làm bài kiểm tra* luôn mở chế độ gõ nghĩa *Theo ngày* (kiến trúc 7.6, Q20). Người dùng chưa có từ thấy
 * trạng thái trống thay cho chip và thẻ mẫu (PRD 3.2).
 */
export function ReviewCard({ data }: { data: Dashboard }) {
  const [mode, setMode] = useState<DashboardMode>('flashcard')

  return (
    <article
      aria-labelledby="dashboard-review-title"
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h2 id="dashboard-review-title" className="font-headline text-headline-md text-on-surface">
            {m.title}
          </h2>
          <p className="font-body text-body-md text-on-surface-variant">{m.subtitle}</p>
        </div>
        {/* Thẻ <p> không được đặt aria-label (axe aria-prohibited-attr): câu đầy đủ cho trình đọc màn hình nằm trong sr-only. */}
        <p className="flex items-center gap-2 rounded-full bg-surface-container-low px-3.5 py-1.5">
          <span className="sr-only">{m.progressLabel(data.reviewedToday, data.dailyGoal)}</span>
          <span aria-hidden="true" className="font-mono text-mono-md text-primary tabular-nums">
            {m.progress(data.reviewedToday, data.dailyGoal)}
          </span>
          <span aria-hidden="true" className="font-label text-label-sm text-on-surface-variant">
            {m.progressUnit}
          </span>
        </p>
      </header>

      {data.totalWords === 0 ? (
        <NoWords hasCategory={data.categoryCount > 0} />
      ) : (
        <>
          <ChipGroup
            label={m.modeLabel}
            value={mode}
            onChange={setMode}
            options={MODES.map((value) => ({ value, label: m.modes[value] }))}
          />
          <div className="flex flex-col gap-4 rounded-lg border border-outline-variant/60 bg-surface-container-low p-6">
            {data.sampleCard ? (
              <SamplePreview card={data.sampleCard} summary={m.summary[mode](data.dueToday, data.categoryCount)} />
            ) : (
              <>
                <div className="flex flex-col items-center gap-2 py-4 text-center">
                  <span className="material-symbols-outlined text-[32px] text-primary" aria-hidden="true">
                    task_alt
                  </span>
                  <p className="font-headline text-title-lg text-on-surface">{m.noDueTitle}</p>
                  <p className="max-w-prose text-body-md text-on-surface-variant">{m.noDueDescription}</p>
                </div>
                <p className={`${summaryRow} justify-end`}>
                  <span className={summaryText}>{m.summary[mode](data.dueToday, data.categoryCount)}</span>
                </p>
              </>
            )}
          </div>
          <footer className="flex flex-wrap items-center gap-3">
            <Link to={`/review?mode=${mode}`} className={primaryButton}>
              <span className="font-label text-label-lg">{m.start[mode]}</span>
            </Link>
            <Link to="/review?mode=daily" className={secondaryButton}>
              <span className="font-label text-label-lg">{m.test}</span>
            </Link>
          </footer>
        </>
      )}
    </article>
  )
}

/** Hàng cuối thẻ mẫu (dashboard.html): nút lật bên trái, dòng tóm tắt chế độ bên phải, kẻ trên. */
const summaryRow = 'flex items-center justify-between gap-3 border-t border-outline-variant/50 pt-2'
const summaryText = 'font-body text-label-sm text-on-surface-variant'

function SamplePreview({ card, summary }: { card: SampleCard; summary: string }) {
  const [flipped, setFlipped] = useState(false)
  const badge = [card.categoryName, card.partOfSpeech ? POS[card.partOfSpeech] : null].filter(Boolean).join(' • ')

  return (
    <>
      <div className="flex items-center justify-between gap-2">
        <span className="inline-flex items-center rounded-full border border-outline-variant/60 bg-surface-container-lowest px-3 py-1 font-label text-label-sm text-on-surface-variant">
          {badge}
        </span>
        <SpeakButton text={card.term} className="size-9 border border-outline-variant/50 bg-surface-container-lowest" />
      </div>
      <div aria-live="polite" className="flex min-h-28 flex-col items-center justify-center gap-2 py-3 text-center">
        {flipped ? (
          <>
            <p className="text-pretty font-headline text-headline-md text-primary">{card.meaning}</p>
            {card.example && (
              <p lang="en" className="max-w-prose text-pretty font-body text-body-md text-on-surface-variant">
                &ldquo;{card.example}&rdquo;
              </p>
            )}
            {card.exampleMeaning && (
              <p className="max-w-prose text-pretty font-body text-label-sm text-on-surface-variant">
                {card.exampleMeaning}
              </p>
            )}
          </>
        ) : (
          <p lang="en" className="break-words font-display text-display-lg text-on-surface">
            {card.term}
          </p>
        )}
      </div>
      <div className={summaryRow}>
        <button
          type="button"
          onClick={() => setFlipped((value) => !value)}
          className="inline-flex items-center gap-1.5 rounded-md font-label text-label-lg text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            flip
          </span>
          {flipped ? m.unflip : m.flip}
        </button>
        <span className={summaryText}>{summary}</span>
      </div>
    </>
  )
}

function NoWords({ hasCategory }: { hasCategory: boolean }) {
  return hasCategory ? (
    <EmptyState
      icon="post_add"
      title={m.noWordsTitle}
      description={m.noWordsDescription}
      action={
        <Link to="/words/new" className={primaryButton}>
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            add
          </span>
          <span className="font-label text-label-lg">{m.addWord}</span>
        </Link>
      }
    />
  ) : (
    <EmptyState
      icon="create_new_folder"
      title={m.newUserTitle}
      description={m.newUserDescription}
      action={
        <Link to="/categories/new" className={primaryButton}>
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            create_new_folder
          </span>
          <span className="font-label text-label-lg">{dashboardMessages.categories.create}</span>
        </Link>
      }
    />
  )
}
