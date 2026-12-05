import { useEffect, useRef } from 'react'

import { FormAlert } from '@/components/form/FormAlert'
import { SpeakButton } from '@/components/shared/SpeakButton'
import type { CurrentItem, FlashcardRating } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'
import { vocabularyMessages } from '@/features/vocabulary/messages'
import { cn } from '@/lib/utils'

const POS = vocabularyMessages.words.partOfSpeech as Record<string, string>

interface FlashCardProps {
  item: CurrentItem
  flipped: boolean
  onFlip: () => void
  pending: boolean
  error: string | null
  onRate: (rating: FlashcardRating) => void
}

const RATINGS: { rating: FlashcardRating; className: string }[] = [
  { rating: 'NOT_REMEMBERED', className: 'bg-error-container px-5 text-on-error-container hover:opacity-90' },
  {
    rating: 'NEED_REVIEW',
    className: 'border border-outline-variant bg-surface-container-low px-5 text-on-surface hover:bg-surface-container',
  },
  { rating: 'MASTERED', className: 'bg-primary px-6 text-on-primary shadow-sm hover:bg-primary-container' },
]

/**
 * Thẻ Flashcard (review-flashcard.html): mặt trước có từ, từ loại, danh mục, nút loa; *Lật thẻ* hiện nghĩa và câu ví dụ;
 * tự chấm 3 mức. Dựng lại theo `itemId` nên mỗi thẻ mới bắt đầu ở mặt trước và focus vào nút lật.
 */
export function FlashCard({ item, flipped, onFlip, pending, error, onRate }: FlashCardProps) {
  const flipRef = useRef<HTMLButtonElement>(null)
  useEffect(() => {
    flipRef.current?.focus()
  }, [])

  const badge = [item.categoryName, item.partOfSpeech ? POS[item.partOfSpeech] : null].filter(Boolean).join(' • ')

  return (
    <div className="flex flex-col gap-5">
      <div className="flex min-h-[260px] flex-col justify-between gap-6 rounded-lg border border-outline-variant/60 bg-surface-container-low p-8">
        <div className="flex items-center justify-between gap-2">
          <span className="inline-flex items-center rounded-full border border-outline-variant/60 bg-surface-container-lowest px-3.5 py-1 font-label text-label-sm text-on-surface-variant">
            {badge}
          </span>
          <SpeakButton
            text={item.term}
            className="size-9 border border-outline-variant/60 bg-surface-container-lowest"
          />
        </div>
        {/* Hai mặt cùng chiều cao tối thiểu (đủ cho nghĩa, câu ví dụ và nghĩa ví dụ dài hai dòng) để các nút chấm không
            dịch chuyển khi lật (UI-01). */}
        <div
          key={flipped ? 'back' : 'front'}
          data-testid="flashcard-face"
          className="flex min-h-44 animate-card-flip flex-col justify-center"
          aria-live="polite"
        >
          {flipped ? (
            <div className="flex flex-col items-center gap-2.5 py-2 text-center">
              <p lang="en" className="font-title text-title-md text-on-surface-variant">
                {item.term}
              </p>
              <p className="text-pretty font-headline text-headline-md text-primary">{item.meaning}</p>
              {item.example && (
                <p lang="en" className="max-w-prose text-pretty font-body text-body-md text-on-surface">
                  &ldquo;{item.example}&rdquo;
                </p>
              )}
              {item.exampleMeaning && (
                <p className="max-w-prose text-pretty font-body text-label-sm text-on-surface-variant">
                  {item.exampleMeaning}
                </p>
              )}
            </div>
          ) : (
            <div className="flex flex-col items-center gap-2 py-4 text-center">
              <p lang="en" className="break-words font-display text-display-lg text-on-surface">
                {item.term}
              </p>
              <p className="font-body text-body-md text-on-surface-variant">{m.flashcard.frontHint}</p>
            </div>
          )}
        </div>
        <div className="flex items-center justify-center border-t border-outline-variant/50 pt-2">
          <button
            ref={flipRef}
            type="button"
            onClick={onFlip}
            aria-pressed={flipped}
            className="inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 font-label text-label-lg text-primary hover:underline"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              flip
            </span>
            {flipped ? m.flashcard.flipBack : m.flashcard.flip}
          </button>
        </div>
      </div>
      {error && <FormAlert message={error} />}
      <div role="group" aria-label={m.flashcard.rateLabel} className="flex flex-wrap items-center gap-2.5">
        {RATINGS.map(({ rating, className }) => (
          <button
            key={rating}
            type="button"
            disabled={pending}
            onClick={() => onRate(rating)}
            className={cn(
              'inline-flex items-center justify-center gap-1.5 rounded-full py-2.5 font-label text-label-lg transition-colors duration-state-change disabled:cursor-not-allowed disabled:opacity-60',
              className,
            )}
          >
            {m.flashcard.ratings[rating]}
          </button>
        ))}
      </div>
    </div>
  )
}
