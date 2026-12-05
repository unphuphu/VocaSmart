import { grammarMessages as m } from '@/features/grammar/messages'

interface GrammarSearchProps {
  value: string
  onChange: (value: string) => void
}

/**
 * Ô tìm ở Topbar của trang Ngữ pháp: lọc ngay thẻ của tab đang mở ở frontend, không gọi API (kiến trúc mục 5.6).
 */
export function GrammarSearch({ value, onChange }: GrammarSearchProps) {
  return (
    <form role="search" onSubmit={(event) => event.preventDefault()} className="relative flex w-72 items-center">
      <input
        type="search"
        aria-label={m.list.searchLabel}
        placeholder={m.list.searchPlaceholder}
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
