import { useState } from 'react'

import { FormAlert } from '@/components/form/FormAlert'
import type { Theme } from '@/features/settings/api'
import { SettingsCard } from '@/features/settings/components/SettingsCard'
import { useUpdateSettings } from '@/features/settings/hooks'
import { settingsMessages as m } from '@/features/settings/messages'
import { applyTheme } from '@/features/settings/theme'
import { errorMessage } from '@/lib/errors'
import { cn } from '@/lib/utils'

const OPTIONS: { value: Theme; icon: string }[] = [
  { value: 'LIGHT', icon: 'light_mode' },
  { value: 'DARK', icon: 'dark_mode' },
  { value: 'SYSTEM', icon: 'contrast' },
]

/** Đổi giao diện áp dụng ngay lên `<html>`, rồi lưu qua API; lưu lỗi thì trả lại lựa chọn cũ. */
export function AppearanceSection({ theme }: { theme: Theme }) {
  const update = useUpdateSettings()
  const [selected, setSelected] = useState<Theme>(theme)
  const [error, setError] = useState<string | null>(null)

  const onChange = (next: Theme) => {
    const previous = selected
    setError(null)
    setSelected(next)
    applyTheme(next)
    update.mutate(
      { theme: next },
      {
        onError: (cause) => {
          setSelected(previous)
          applyTheme(previous)
          setError(m.appearance.saveFailed(errorMessage(cause)))
        },
      },
    )
  }

  return (
    <SettingsCard id="appearance" title={m.appearance.title} subtitle={m.appearance.subtitle}>
      {error && <FormAlert message={error} />}
      <fieldset className="flex flex-col" aria-busy={update.isPending || undefined}>
        <legend className="mb-3 font-label text-label-lg text-on-surface">{m.appearance.legend}</legend>
        <div className="grid grid-cols-3 gap-3">
          {OPTIONS.map((option) => {
            const checked = selected === option.value
            return (
              <label
                key={option.value}
                className={cn(
                  'flex cursor-pointer items-center gap-3 rounded-md border px-4 py-3 transition-colors duration-state-change has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-primary',
                  checked
                    ? 'border-primary bg-secondary-container text-on-secondary-container'
                    : 'border-outline-variant text-on-surface hover:bg-surface-container-low',
                )}
              >
                <input
                  type="radio"
                  name="theme"
                  value={option.value}
                  checked={checked}
                  onChange={() => onChange(option.value)}
                  className="sr-only"
                />
                <span
                  className={cn('material-symbols-outlined text-[20px]', checked && 'icon-filled')}
                  aria-hidden="true"
                >
                  {option.icon}
                </span>
                <span className="font-label text-label-lg">{m.appearance[option.value]}</span>
              </label>
            )
          })}
        </div>
      </fieldset>
    </SettingsCard>
  )
}
