import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'

import { vocabularyMessages as m } from '@/features/vocabulary/messages'

/** Chờ người dùng ngừng gõ 250 ms rồi mới lọc (kiến trúc mục 5.6). */
const DEBOUNCE_MS = 250

/**
 * Ô tìm ở Topbar của trang Quản lý danh mục: lọc từ của danh mục đang chọn qua `?q=` (kiến trúc mục 5.6).
 * Đổi từ khóa thì về trang 1.
 */
export function WordSearch() {
  const [searchParams, setSearchParams] = useSearchParams()
  const urlQuery = searchParams.get('q') ?? ''
  const [value, setValue] = useState(urlQuery)
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined)

  useEffect(() => () => clearTimeout(timer.current), [])

  const apply = (next: string) =>
    setSearchParams(
      (params) => {
        const trimmed = next.trim()
        if (trimmed) params.set('q', trimmed)
        else params.delete('q')
        params.delete('page')
        return params
      },
      { replace: true },
    )

  const onChange = (next: string) => {
    setValue(next)
    clearTimeout(timer.current)
    timer.current = setTimeout(() => apply(next), DEBOUNCE_MS)
  }

  return (
    <form
      role="search"
      onSubmit={(event) => {
        event.preventDefault()
        clearTimeout(timer.current)
        apply(value)
      }}
      className="relative flex w-72 items-center"
    >
      <input
        type="search"
        aria-label={m.words.searchLabel}
        placeholder={m.words.searchPlaceholder}
        maxLength={50}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        className="w-full rounded-full border border-outline-variant/80 bg-surface-container-lowest py-2 pr-11 pl-4 font-body text-body-md text-on-surface outline-none transition-colors duration-state-change placeholder:text-outline focus:border-primary focus:ring-2 focus:ring-primary/20"
      />
      <span
        className="material-symbols-outlined pointer-events-none absolute right-3.5 text-[20px] text-on-surface-variant"
        aria-hidden="true"
      >
        search
      </span>
    </form>
  )
}
