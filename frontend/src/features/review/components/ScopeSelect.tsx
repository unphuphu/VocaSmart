import { SelectChevron } from '@/components/form/SelectChevron'
import type { ReviewMode, ScopeOption } from '@/features/review/api'
import { reviewMessages as m } from '@/features/review/messages'
import { allLabel, groupByScope, optionKey, optionLabel } from '@/features/review/scopeOptions'

interface ScopeSelectProps {
  mode: ReviewMode
  options: ScopeOption[]
  value: string
  onChange: (key: string) => void
}

/** Ô "Phạm vi:" cạnh nhóm chip chế độ (review-daily.html). Nhiều nhóm phạm vi ⇒ chia `optgroup`. */
export function ScopeSelect({ mode, options, value, onChange }: ScopeSelectProps) {
  const groups = groupByScope(options)
  const label = (option: ScopeOption) => (option.scope === 'ALL' ? allLabel(mode, option.count) : optionLabel(option))
  return (
    <div className="flex items-center gap-2">
      <label htmlFor="review-scope" className="font-label text-label-sm text-on-surface-variant">
        {m.scope.label}
      </label>
      <div className="relative">
        <select
          id="review-scope"
          value={value}
          onChange={(event) => onChange(event.target.value)}
          className="appearance-none rounded-full border border-outline-variant/80 bg-surface-container-lowest py-1.5 pl-4 pr-9 font-label text-label-sm text-on-surface focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20"
        >
          {groups.length > 1
            ? groups.map((group) => (
                <optgroup key={group.scope} label={m.scope.groups[group.scope]}>
                  {group.options.map((option) => (
                    <option key={optionKey(option)} value={optionKey(option)}>
                      {label(option)}
                    </option>
                  ))}
                </optgroup>
              ))
            : options.map((option) => (
                <option key={optionKey(option)} value={optionKey(option)}>
                  {label(option)}
                </option>
              ))}
        </select>
        <SelectChevron className="text-[18px]" />
      </div>
    </div>
  )
}
