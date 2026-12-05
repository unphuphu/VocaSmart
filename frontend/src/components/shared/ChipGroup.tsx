import { cn } from '@/lib/utils'

export interface ChipOption<T extends string> {
  value: T
  label: string
  /** Số hiển thị trong ngoặc, ví dụ "Cần ôn hôm nay (3)". */
  count?: number
}

interface ChipGroupProps<T extends string> {
  label: string
  options: ChipOption<T>[]
  value: T
  onChange: (value: T) => void
}

/** Nhóm chip lọc dạng viên thuốc, chọn một; mỗi chip là nút có `aria-pressed` (theo categories.html). */
export function ChipGroup<T extends string>({ label, options, value, onChange }: ChipGroupProps<T>) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap items-center gap-2">
      {options.map((option) => {
        const selected = option.value === value
        return (
          <button
            key={option.value}
            type="button"
            aria-pressed={selected}
            onClick={() => onChange(option.value)}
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
            {option.count === undefined ? option.label : `${option.label} (${option.count})`}
          </button>
        )
      })}
    </div>
  )
}
