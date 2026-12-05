import type { ComponentPropsWithRef } from 'react'

import { cn } from '@/lib/utils'

export interface TextAreaFieldProps extends Omit<ComponentPropsWithRef<'textarea'>, 'id'> {
  id: string
  label: string
  hint?: string
  error?: string
}

/** Ô nhập nhiều dòng có nhãn, gợi ý và lỗi gắn `aria-describedby`, cùng kiểu với TextField. */
export function TextAreaField({ id, label, hint, error, className, ...props }: TextAreaFieldProps) {
  const hintId = hint ? `${id}-hint` : undefined
  const errorId = error ? `${id}-error` : undefined
  const describedBy = [errorId, hintId].filter(Boolean).join(' ') || undefined

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {label}
      </label>
      <textarea
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={cn(
          'w-full resize-y rounded-md border bg-surface-container-lowest px-4 py-2.5 font-body text-body-md text-on-surface outline-none transition-colors duration-state-change placeholder:text-on-surface-variant/70 focus:ring-1 disabled:opacity-60',
          error
            ? 'border-error focus:border-error focus:ring-error'
            : 'border-outline-variant focus:border-primary focus:ring-primary',
          className,
        )}
        {...props}
      />
      {error && (
        <p id={errorId} className="flex items-start gap-1.5 font-body text-label-sm text-error">
          <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
            error
          </span>
          {error}
        </p>
      )}
      {hint && !error && (
        <p id={hintId} className="font-body text-label-sm text-on-surface-variant">
          {hint}
        </p>
      )}
    </div>
  )
}
