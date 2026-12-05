import { SpeakButton } from '@/components/shared/SpeakButton'
import type { PartOfSpeech } from '@/features/vocabulary/api'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'

interface WordPreviewProps {
  categoryName?: string
  term: string
  partOfSpeech: PartOfSpeech | null
  meaning: string
  example: string
  exampleMeaning: string
}

/** Thẻ xem trước theo thời gian thực (word-create.html, "Xem trước thẻ từ"). */
export function WordPreview({ categoryName, term, partOfSpeech, meaning, example, exampleMeaning }: WordPreviewProps) {
  return (
    <div className="flex flex-col gap-5">
      <header className="flex items-center justify-between gap-2">
        <h2 id="word-preview-heading" className="font-headline text-title-lg text-on-surface">
          {m.wordForm.previewTitle}
        </h2>
        {categoryName && (
          <span className="inline-flex items-center rounded-full bg-secondary-container px-3 py-1 font-label text-label-sm text-on-secondary-container">
            {categoryName}
          </span>
        )}
      </header>
      <div
        data-testid="word-preview"
        className="flex flex-col gap-3 rounded-lg border border-outline-variant/60 bg-surface-container-low p-5"
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex min-w-0 flex-col gap-1">
            <span lang="en" className="font-headline text-headline-md break-words text-on-surface">
              {term || m.wordForm.previewTerm}
            </span>
            {partOfSpeech && (
              <span className="font-label text-label-sm text-primary">{m.words.partOfSpeech[partOfSpeech]}</span>
            )}
          </div>
          {term && <SpeakButton text={term} className="size-9 border border-outline-variant/60 bg-surface-container-lowest" />}
        </div>
        <p className="font-body text-body-lg font-medium break-words text-primary">
          {meaning || m.wordForm.previewMeaning}
        </p>
        {(example || exampleMeaning) && (
          <div className="flex flex-col gap-1 border-t border-outline-variant/40 pt-2">
            {example && (
              <p lang="en" className="font-body text-body-md text-pretty break-words text-on-surface">
                &ldquo;{example}&rdquo;
              </p>
            )}
            {exampleMeaning && (
              <p className="font-body text-label-sm text-pretty break-words text-on-surface-variant">
                {exampleMeaning}
              </p>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
