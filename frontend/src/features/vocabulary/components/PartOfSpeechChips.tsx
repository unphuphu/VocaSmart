import type { PartOfSpeech } from '@/features/vocabulary/api'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { PARTS_OF_SPEECH } from '@/features/vocabulary/schemas'
import { cn } from '@/lib/utils'

interface PartOfSpeechChipsProps {
  value: PartOfSpeech | null
  onChange: (value: PartOfSpeech | null) => void
}

/** Chip chọn từ loại (word-create.html, `.pos-chip`). Không bắt buộc: bấm lại chip đang chọn để bỏ chọn. */
export function PartOfSpeechChips({ value, onChange }: PartOfSpeechChipsProps) {
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-2 font-label text-label-lg text-on-surface">{m.wordForm.partOfSpeech}</legend>
      <div role="group" aria-label={m.wordForm.partOfSpeechGroup} className="flex flex-wrap items-center gap-2">
        {PARTS_OF_SPEECH.map((pos) => {
          const selected = pos === value
          return (
            <button
              key={pos}
              type="button"
              aria-pressed={selected}
              onClick={() => onChange(selected ? null : pos)}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-full px-4 py-1.5 font-label text-label-sm transition-colors duration-state-change',
                selected
                  ? 'bg-secondary-container text-on-secondary-container'
                  : 'border border-outline-variant/70 bg-surface-container-low text-on-surface hover:bg-secondary-container hover:text-on-secondary-container',
              )}
            >
              {selected && (
                <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                  check
                </span>
              )}
              {m.words.partOfSpeech[pos]}
            </button>
          )
        })}
      </div>
    </fieldset>
  )
}
