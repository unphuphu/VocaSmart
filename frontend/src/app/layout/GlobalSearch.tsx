import { useEffect, useId, useState, type KeyboardEvent } from 'react'
import { useNavigate } from 'react-router'

import { searchMessages as m } from '@/features/search/messages'
import { SEARCH_MAX_LENGTH, SEARCH_MIN_LENGTH, type SearchItem, type SearchResultType } from '@/features/search/api'
import { useSearch } from '@/features/search/hooks'

/** Chờ người dùng ngừng gõ 250 ms rồi mới gọi API (kiến trúc mục 5.6). */
const DEBOUNCE_MS = 250

const TYPE_ICONS: Record<SearchResultType, string> = {
  WORD: 'translate',
  TENSE: 'schedule',
  STRUCTURE: 'account_tree',
}

/**
 * Ô tìm kiếm toàn cục ở Topbar (PRD 4.9, kiến trúc mục 5.6). Gợi ý từ 2 ký tự, tối đa 10 kết quả; chọn gợi ý thì mở
 * danh mục chứa từ (kèm `?q=` để lọc đúng từ) hoặc trang chi tiết ngữ pháp. Bàn phím: mũi tên lên/xuống, Enter, Esc.
 * Trang Ngữ pháp và Quản lý danh mục tự truyền ô tìm riêng cho `Page` nên không dùng component này.
 */
export function GlobalSearch() {
  const navigate = useNavigate()
  const listboxId = useId()
  const [value, setValue] = useState('')
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState(false)
  const [activeIndex, setActiveIndex] = useState(-1)

  const trimmed = value.trim()
  const enabled = trimmed.length >= SEARCH_MIN_LENGTH
  const search = useSearch(query)
  const items = search.data?.items ?? []
  const expanded = open && enabled

  useEffect(() => {
    const timer = setTimeout(() => {
      setQuery(trimmed)
      setActiveIndex(-1)
    }, DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [trimmed])

  const select = (item: SearchItem) => {
    setValue('')
    setQuery('')
    setOpen(false)
    setActiveIndex(-1)
    if (item.type === 'WORD' && item.categoryId) {
      void navigate(`/categories/${item.categoryId}?q=${encodeURIComponent(item.title)}`)
    } else if (item.type !== 'WORD') {
      void navigate(`/grammar/${item.id}`)
    }
  }

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Escape') {
      if (expanded) {
        event.preventDefault()
        setOpen(false)
        setActiveIndex(-1)
      }
      return
    }
    if (!enabled) return
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      setOpen(true)
      if (items.length === 0) return
      setActiveIndex((current) => {
        if (event.key === 'ArrowDown') return current < items.length - 1 ? current + 1 : 0
        return current > 0 ? current - 1 : items.length - 1
      })
      return
    }
    if (event.key === 'Enter' && expanded) {
      const item = items[activeIndex] ?? items[0]
      if (item) {
        event.preventDefault()
        select(item)
      }
    }
  }

  const optionId = (index: number) => `${listboxId}-option-${index}`
  const hasList = expanded && !search.isError && items.length > 0

  return (
    <div role="search" className="relative flex w-72 items-center">
      <input
        type="search"
        role="combobox"
        aria-label={m.label}
        aria-expanded={expanded}
        aria-controls={hasList ? listboxId : undefined}
        aria-autocomplete="list"
        aria-activedescendant={hasList && activeIndex >= 0 ? optionId(activeIndex) : undefined}
        placeholder={m.placeholder}
        maxLength={SEARCH_MAX_LENGTH}
        autoComplete="off"
        value={value}
        onChange={(event) => {
          const next = event.target.value
          setValue(next)
          setActiveIndex(-1)
          setOpen(next.trim().length >= SEARCH_MIN_LENGTH)
        }}
        onFocus={() => {
          if (enabled) setOpen(true)
        }}
        onBlur={() => setOpen(false)}
        onKeyDown={onKeyDown}
        className="w-full rounded-full border border-outline-variant/80 bg-surface-container-lowest py-2 pr-11 pl-4 font-body text-body-md text-on-surface outline-none transition-colors duration-state-change placeholder:text-outline focus:border-primary focus:ring-2 focus:ring-primary/20"
      />
      <span
        className="material-symbols-outlined pointer-events-none absolute right-3.5 text-[20px] text-on-surface-variant"
        aria-hidden="true"
      >
        search
      </span>

      {expanded && (
        <div className="absolute top-[calc(100%+0.5rem)] right-0 left-0 z-30 overflow-hidden rounded-lg border border-outline-variant/70 bg-surface-container-lowest shadow-lg">
          {search.isFetching && (
            <p role="status" className="px-4 py-3 font-body text-body-md text-on-surface-variant">
              {m.loading}
            </p>
          )}
          {!search.isFetching && search.isError && (
            <p role="alert" className="px-4 py-3 font-body text-body-md text-error">
              {m.error}
            </p>
          )}
          {!search.isFetching && !search.isError && items.length === 0 && (
            <p role="status" className="px-4 py-3 font-body text-body-md text-on-surface-variant">
              {m.empty}
            </p>
          )}
          {!search.isError && items.length > 0 && (
            <ul role="listbox" id={listboxId} aria-label={m.listLabel} className="max-h-80 overflow-y-auto py-1">
              {items.map((item, index) => {
                const active = index === activeIndex
                return (
                  <li
                    key={`${item.type}-${item.id}`}
                    id={optionId(index)}
                    role="option"
                    aria-selected={active}
                    aria-label={m.optionLabel(item.title, item.subtitle)}
                    onMouseDown={(event) => event.preventDefault()}
                    onMouseEnter={() => setActiveIndex(index)}
                    onClick={() => select(item)}
                    className={`flex cursor-pointer items-center gap-3 px-4 py-2.5 ${
                      active ? 'bg-surface-container-high' : 'hover:bg-surface-container-low'
                    }`}
                  >
                    <span className="material-symbols-outlined text-[20px] text-on-surface-variant" aria-hidden="true">
                      {TYPE_ICONS[item.type]}
                    </span>
                    <span className="flex min-w-0 flex-1 flex-col">
                      <span className="truncate font-label text-label-lg text-on-surface">{item.title}</span>
                      <span className="truncate font-body text-label-sm text-on-surface-variant">{item.subtitle}</span>
                    </span>
                    <span className="shrink-0 font-body text-label-sm text-outline">{m.type[item.type]}</span>
                  </li>
                )
              })}
            </ul>
          )}
        </div>
      )}
    </div>
  )
}
