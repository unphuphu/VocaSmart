import type { ComponentPropsWithRef } from 'react'

import { SelectChevron } from '@/components/form/SelectChevron'
import { cn } from '@/lib/utils'

export interface SelectFieldProps extends Omit<ComponentPropsWithRef<'select'>, 'id'> {
  id: string
  label: string
  error?: string
  options: { value: string; label: string }[]
  placeholder?: string
}

/** Ô chọn có nhãn và lỗi gắn `aria-describedby`, cùng kiểu với TextField. */
export function SelectField({ id, label, error, options, placeholder, className, ...props }: SelectFieldProps) {
  const errorId = error ? `${id}-error` : undefined
  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {label}
      </label>
      <div className="relative">
        <select
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={errorId}
          className={cn(
            'w-full appearance-none rounded-md border bg-surface-container-lowest py-2.5 pr-10 pl-4 font-body text-body-md text-on-surface outline-none transition-colors duration-state-change focus:ring-1 disabled:opacity-60',
            error
              ? 'border-error focus:border-error focus:ring-error'
              : 'border-outline-variant focus:border-primary focus:ring-primary',
            className,
          )}
          {...props}
        >
          {placeholder !== undefined && (
            <option value="" disabled>
              {placeholder}
            </option>
          )}
          {options.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
        <SelectChevron />
      </div>
      {error && (
        <p id={errorId} className="flex items-start gap-1.5 font-body text-label-sm text-error">
          <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
            error
          </span>
          {error}
        </p>
      )}
    </div>
  )
}
