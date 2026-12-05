import type { ComponentPropsWithRef, ReactNode } from 'react'

import { cn } from '@/lib/utils'

export interface TextFieldProps extends Omit<ComponentPropsWithRef<'input'>, 'id'> {
  id: string
  label: string
  /** Tên icon Material Symbols hiện bên trái ô (theo login.html/register.html). */
  icon?: string
  hint?: string
  error?: string
  /** Nút đặt ở mép phải ô, ví dụ nút hiện/ẩn mật khẩu. */
  trailing?: ReactNode
  /** Bộ đếm ký tự hiện ở góc phải dưới ô, ví dụ "12/60". */
  counter?: string
}

const inputBase =
  'w-full rounded-md border bg-surface-container-lowest py-2.5 font-body text-body-md text-on-surface outline-none placeholder:text-on-surface-variant/70 transition-colors duration-state-change focus:ring-1 disabled:opacity-60'

/** Ô nhập có nhãn, gợi ý và lỗi gắn `aria-describedby` (kiến trúc mục 9.4). */
export function TextField({ id, label, icon, hint, error, trailing, counter, className, ...inputProps }: TextFieldProps) {
  const hintId = hint ? `${id}-hint` : undefined
  const errorId = error ? `${id}-error` : undefined
  const counterId = counter !== undefined ? `${id}-counter` : undefined
  const describedBy = [errorId, hintId, counterId].filter(Boolean).join(' ') || undefined

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {label}
      </label>
      <div className="relative flex items-center">
        {icon && (
          <span
            className="material-symbols-outlined pointer-events-none absolute left-3.5 text-[20px] text-on-surface-variant"
            aria-hidden="true"
          >
            {icon}
          </span>
        )}
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={cn(
            inputBase,
            icon ? 'pl-11' : 'pl-4',
            trailing ? 'pr-11' : 'pr-4',
            error
              ? 'border-error focus:border-error focus:ring-error'
              : 'border-outline-variant focus:border-primary focus:ring-primary',
            className,
          )}
          {...inputProps}
        />
        {trailing}
      </div>
      {(error || hint || counter !== undefined) && (
        <div className="flex items-start justify-between gap-3">
          {error ? (
            <p id={errorId} className="flex items-start gap-1.5 font-body text-label-sm text-error">
              <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                error
              </span>
              {error}
            </p>
          ) : hint ? (
            <p id={hintId} className="font-body text-label-sm text-on-surface-variant">
              {hint}
            </p>
          ) : (
            <span />
          )}
          {counter !== undefined && (
            <span id={counterId} className="shrink-0 font-mono text-label-sm text-on-surface-variant tabular-nums">
              {counter}
            </span>
          )}
        </div>
      )}
    </div>
  )
}
