import { SelectChevron } from '@/components/form/SelectChevron'
import type { ReviewMode, ScopeOption } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'
import { optionKey, optionLabel } from '@/features/review/scopeOptions'

const primaryButton =
  'inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container disabled:cursor-not-allowed disabled:opacity-60'

interface StartPanelProps {
  mode: ReviewMode
  option: ScopeOption | undefined
  pending: boolean
  onStart: () => void
}

/** Bước chọn phạm vi của các chế độ có ô "Phạm vi" ở thanh trên: tóm tắt phiên và nút Bắt đầu. */
export function StartPanel({ mode, option, pending, onStart }: StartPanelProps) {
  const count = option?.count ?? 0
  return (
    <div className="flex flex-col gap-5 rounded-lg border border-outline-variant/60 bg-surface-container-low p-6">
      <div className="flex flex-col gap-1">
        <h3 className="font-headline text-title-lg text-on-surface">{m.start.heading}</h3>
        <p className="font-body text-body-md text-on-surface-variant">
          {mode === 'FLASHCARD' ? m.start.flashcardDescription(count) : m.start.description(count)}
        </p>
      </div>
      <div>
        <button type="button" onClick={onStart} disabled={pending || !option} className={primaryButton}>
          {pending ? m.start.starting : m.start.button}
        </button>
      </div>
    </div>
  )
}

interface CategoryPickerProps {
  options: ScopeOption[]
  value: string
  onChange: (key: string) => void
  pending: boolean
  onStart: () => void
}

/** Bước 1 của chế độ Theo danh mục (review-by-category.html): chọn danh mục rồi nhấn Đồng ý. */
export function CategoryPicker({ options, value, onChange, pending, onStart }: CategoryPickerProps) {
  return (
    <div className="flex flex-col gap-5 rounded-lg border border-outline-variant/60 bg-surface-container-low p-6">
      <div className="flex flex-col gap-1">
        <h3 className="font-headline text-title-lg text-on-surface">{m.start.categoryHeading}</h3>
        <p className="font-body text-body-md text-on-surface-variant">
          {options.length === 0 ? m.start.noCategories : m.start.categoryDescription}
        </p>
      </div>
      {options.length > 0 && (
        <form
          className="flex flex-col items-stretch gap-3 sm:flex-row sm:items-center"
          onSubmit={(event) => {
            event.preventDefault()
            onStart()
          }}
        >
          <div className="relative flex-1">
            <select
              aria-label={m.start.categorySelect}
              value={value}
              onChange={(event) => onChange(event.target.value)}
              className="w-full appearance-none rounded-md border border-outline-variant bg-surface-container-lowest py-2.5 pr-10 pl-4 font-body text-body-md text-on-surface focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
            >
              {options.map((option) => (
                <option key={optionKey(option)} value={optionKey(option)}>
                  {optionLabel(option)}
                </option>
              ))}
            </select>
            <SelectChevron />
          </div>
          <button type="submit" disabled={pending} className={primaryButton}>
            {pending ? m.start.starting : m.start.confirm}
          </button>
        </form>
      )}
    </div>
  )
}
