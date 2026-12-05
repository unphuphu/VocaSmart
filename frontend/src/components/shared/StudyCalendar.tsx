import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'

import { sharedMessages } from '@/components/shared/messages'
import { cn } from '@/lib/utils'

const m = sharedMessages.calendar

interface StudyCalendarProps {
  title: string
  /** Tháng đang hiển thị, dạng `YYYY-MM`. */
  month: string
  /** Ngày hiện tại theo múi giờ người dùng (`YYYY-MM-DD`), do backend trả. */
  today: string
  /** Các ngày đã học trong tháng (`YYYY-MM-DD`). */
  studiedDates: string[]
  studiedDays: number
  totalDays: number
  onMonthChange: (month: string) => void
  /** Đang tải tháng khác: làm mờ lưới và đặt `aria-busy`. */
  busy?: boolean
}

/** `('2026-12', 1)` ⇒ `'2027-01'`. */
function shiftMonth(month: string, delta: number): string {
  const [year, mon] = month.split('-').map(Number) as [number, number]
  const index = year * 12 + (mon - 1) + delta
  return `${Math.floor(index / 12)}-${String((index % 12) + 1).padStart(2, '0')}`
}

/** Các tuần của tháng, mỗi tuần 7 ô từ thứ Hai; ô ngoài tháng là `null`. */
function buildWeeks(year: number, month: number, totalDays: number): (number | null)[][] {
  const offset = (new Date(Date.UTC(year, month - 1, 1)).getUTCDay() + 6) % 7
  const cells: (number | null)[] = [
    ...Array.from({ length: offset }, () => null),
    ...Array.from({ length: totalDays }, (_, i) => i + 1),
  ]
  while (cells.length % 7 !== 0) cells.push(null)
  const weeks: (number | null)[][] = []
  for (let i = 0; i < cells.length; i += 7) weeks.push(cells.slice(i, i + 7))
  return weeks
}

/**
 * Lịch tháng đánh dấu ngày đã học (dashboard.html, "Lịch học tập"). Lưới theo mẫu ARIA grid: Tab vào lưới đặt focus
 * lên một ngày (hôm nay nếu thuộc tháng, không thì ngày 1), phím mũi tên đi qua các ngày, Home/End về đầu/cuối tuần,
 * Page Up/Page Down chuyển tháng. Không cho sang tháng sau tháng hiện tại vì chưa có ngày học.
 */
export function StudyCalendar({
  title,
  month,
  today,
  studiedDates,
  studiedDays,
  totalDays,
  onMonthChange,
  busy = false,
}: StudyCalendarProps) {
  const id = useId()
  const [year, mon] = month.split('-').map(Number) as [number, number]
  const weeks = buildWeeks(year, mon, totalDays)
  const studied = new Set(studiedDates)
  const todayDay = today.startsWith(`${month}-`) ? Number(today.slice(8, 10)) : null
  const canGoNext = month < today.slice(0, 7)

  // Ngày đang giữ focus của lưới, gắn với tháng: đổi tháng thì về ngày mặc định.
  const [active, setActive] = useState<{ month: string; day: number } | null>(null)
  const activeDay = active?.month === month ? active.day : (todayDay ?? 1)
  const cellRefs = useRef(new Map<number, HTMLDivElement>())
  const focusPending = useRef(false)

  useEffect(() => {
    if (!focusPending.current) return
    focusPending.current = false
    cellRefs.current.get(activeDay)?.focus()
  }, [month, activeDay])

  const goTo = (next: string) => {
    if (next > month && !canGoNext) return
    onMonthChange(next)
  }

  const onKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    const weekday = (new Date(Date.UTC(year, mon - 1, activeDay)).getUTCDay() + 6) % 7
    const moves: Record<string, number> = {
      ArrowLeft: -1,
      ArrowRight: 1,
      ArrowUp: -7,
      ArrowDown: 7,
      Home: -weekday,
      End: 6 - weekday,
    }
    if (event.key === 'PageUp' || event.key === 'PageDown') {
      event.preventDefault()
      focusPending.current = true
      goTo(shiftMonth(month, event.key === 'PageUp' ? -1 : 1))
      return
    }
    const move = moves[event.key]
    if (move === undefined) return
    event.preventDefault()
    const day = Math.min(totalDays, Math.max(1, activeDay + move))
    focusPending.current = true
    setActive({ month, day })
  }

  const navButton =
    'inline-flex size-8 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-transparent disabled:hover:text-on-surface-variant'

  return (
    <div className="flex flex-col gap-4">
      <header className="flex items-center justify-between gap-2">
        <h2 className="font-headline text-title-lg text-on-surface">{title}</h2>
        <div className="flex items-center gap-1">
          <button type="button" aria-label={m.previous} onClick={() => goTo(shiftMonth(month, -1))} className={navButton}>
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              chevron_left
            </span>
          </button>
          <span id={`${id}-month`} aria-live="polite" className="font-label text-label-sm text-primary">
            {m.month(year, mon)}
          </span>
          <button
            type="button"
            aria-label={m.next}
            disabled={!canGoNext}
            onClick={() => goTo(shiftMonth(month, 1))}
            className={navButton}
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              chevron_right
            </span>
          </button>
        </div>
      </header>

      <p id={`${id}-hint`} className="sr-only">
        {m.keyboardHint}
      </p>
      <div
        role="grid"
        aria-labelledby={`${id}-month`}
        aria-describedby={`${id}-hint`}
        aria-busy={busy || undefined}
        onKeyDown={onKeyDown}
        className={cn('flex flex-col gap-1.5 transition-opacity duration-state-change', busy && 'opacity-60')}
      >
        <div role="row" className="grid grid-cols-7 gap-1.5 text-center">
          {m.weekdays.map((label, index) => (
            <span
              key={label}
              role="columnheader"
              aria-label={m.weekdayNames[index]}
              className="font-label text-label-sm text-on-surface-variant"
            >
              {label}
            </span>
          ))}
        </div>
        {weeks.map((week, weekIndex) => (
          <div key={weekIndex} role="row" className="grid grid-cols-7 gap-1.5 text-center">
            {week.map((day, index) => {
              if (day === null) return <span key={`empty-${index}`} role="gridcell" className="h-8" />
              const date = `${month}-${String(day).padStart(2, '0')}`
              const isStudied = studied.has(date)
              const isToday = day === todayDay
              return (
                <div
                  key={day}
                  ref={(element) => {
                    if (element) cellRefs.current.set(day, element)
                    else cellRefs.current.delete(day)
                  }}
                  role="gridcell"
                  tabIndex={day === activeDay ? 0 : -1}
                  aria-label={m.day(day, mon, year, { studied: isStudied, today: isToday })}
                  aria-current={isToday ? 'date' : undefined}
                  data-studied={isStudied || undefined}
                  onClick={() => setActive({ month, day })}
                  className={cn(
                    'inline-flex h-8 items-center justify-center rounded-full font-mono text-label-sm tabular-nums focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
                    isToday
                      ? 'border-2 border-primary bg-secondary-container text-on-secondary-container'
                      : isStudied
                        ? 'bg-primary text-on-primary'
                        : 'bg-surface-container-low text-on-surface-variant',
                  )}
                >
                  {isStudied ? (
                    <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
                      check
                    </span>
                  ) : (
                    <span aria-hidden="true">{day}</span>
                  )}
                </div>
              )
            })}
          </div>
        ))}
      </div>

      <div className="flex items-center justify-between gap-2 border-t border-outline-variant/40 pt-2">
        <div className="flex items-center gap-2">
          <span
            className="inline-flex size-4 items-center justify-center rounded-full bg-primary text-on-primary"
            aria-hidden="true"
          >
            <span className="material-symbols-outlined text-[11px]">check</span>
          </span>
          <span className="font-body text-label-sm text-on-surface-variant">{m.legend}</span>
        </div>
        <span className="font-mono text-mono-md text-primary tabular-nums">{m.studied(studiedDays, totalDays)}</span>
      </div>
    </div>
  )
}
