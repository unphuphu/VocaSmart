import type { ComponentPropsWithRef } from 'react'

import { grammarMessages } from '@/features/grammar/messages'

type ControlProps = Omit<ComponentPropsWithRef<'input'> & ComponentPropsWithRef<'textarea'>, 'id' | 'maxLength' | 'max'>

interface GrammarFormFieldProps extends ControlProps {
  id: string
  label: string
  /** Độ dài hiện tại (chưa cắt khoảng trắng) để hiện bộ đếm "n/tối đa", hoặc "n ký tự" khi không giới hạn. */
  length: number
  /** Bỏ trống ⇒ không giới hạn độ dài (mô tả, ví dụ: Q47). */
  maxChars?: number
  hint?: string
  error?: string
  /** `rows` ⇒ ô nhiều dòng. */
  rows?: number
  /** Công thức: font mono, màu chủ đạo (grammar-create.html). */
  mono?: boolean
}

/**
 * Ô nhập của form ngữ pháp: nhãn, gợi ý, lỗi và bộ đếm ký tự gắn `aria-describedby`; có `maxChars` thì `maxLength`
 * chặn ký tự thừa.
 * Chuỗi class viết tĩnh, không qua `cn()`, vì `twMerge` mặc định bỏ mất cỡ chữ (`text-mono-md`) khi đi cùng class
 * màu chữ (SPEC-phase3-polish, UI-A); `TextField` dùng chung đi qua `cn()` nên không dùng được cho ô công thức.
 */
export function GrammarFormField({ id, label, length, maxChars, hint, error, rows, mono, ...props }: GrammarFormFieldProps) {
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const counterId = `${id}-counter`
  const describedBy = [error ? errorId : undefined, hint && !error ? hintId : undefined, counterId]
    .filter(Boolean)
    .join(' ')

  const font = mono ? 'font-mono text-mono-md text-primary' : 'font-body text-body-md text-on-surface'
  const border = error
    ? 'border-error focus:border-error focus:ring-error'
    : 'border-outline-variant focus:border-primary focus:ring-primary'
  const className = `w-full rounded-md border bg-surface-container-lowest px-4 py-2.5 outline-none transition-colors duration-state-change placeholder:text-on-surface-variant/70 focus:ring-1 disabled:opacity-60 ${font} ${border}`
  const shared = {
    id,
    maxLength: maxChars,
    'aria-invalid': error ? true : undefined,
    'aria-describedby': describedBy,
  }

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {label}
      </label>
      {rows ? (
        <textarea
          {...(props as ComponentPropsWithRef<'textarea'>)}
          {...shared}
          rows={rows}
          className={`${className} resize-y`}
        />
      ) : (
        <input {...(props as ComponentPropsWithRef<'input'>)} {...shared} type="text" className={className} />
      )}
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
        <span id={counterId} className="shrink-0 font-mono text-label-sm text-on-surface-variant tabular-nums">
          {maxChars === undefined
            ? grammarMessages.form.counterUnlimited(length)
            : grammarMessages.form.counter(length, maxChars)}
        </span>
      </div>
    </div>
  )
}
