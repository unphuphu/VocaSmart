import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it, vi } from 'vitest'

import { StudyCalendar } from '@/components/shared/StudyCalendar'

function renderCalendar(month = '2026-12', onMonthChange = vi.fn()) {
  render(
    <StudyCalendar
      title="Lịch học tập"
      month={month}
      today="2026-12-05"
      studiedDates={['2026-12-01', '2026-12-05']}
      studiedDays={2}
      totalDays={month === '2026-02' ? 28 : 31}
      onMonthChange={onMonthChange}
    />,
  )
  return onMonthChange
}

const cell = (name: RegExp) => screen.getByRole('gridcell', { name })

describe('StudyCalendar', () => {
  it('xếp tuần từ thứ Hai: 1/12/2026 là thứ Ba', () => {
    renderCalendar()
    const rows = screen.getAllByRole('row')
    expect(within(rows[0]!).getAllByRole('columnheader').map((h) => h.textContent)).toEqual([
      'T2',
      'T3',
      'T4',
      'T5',
      'T6',
      'T7',
      'CN',
    ])
    const firstWeek = within(rows[1]!).getAllByRole('gridcell')
    expect(firstWeek[0]).not.toHaveAccessibleName()
    expect(firstWeek[1]).toHaveAccessibleName('1 tháng 12, 2026, đã học')
    expect(screen.getByText('2 / 31 ngày')).toBeInTheDocument()
  })

  it('tháng 2/2026 có 28 ngày, bắt đầu vào Chủ nhật', () => {
    renderCalendar('2026-02')
    const rows = screen.getAllByRole('row')
    expect(within(rows[1]!).getAllByRole('gridcell')[6]).toHaveAccessibleName('1 tháng 2, 2026, chưa học')
    expect(screen.queryByRole('gridcell', { name: /^29 tháng 2/ })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tháng sau' })).toBeEnabled()
  })

  it('Tab vào lưới đặt focus lên hôm nay; phím mũi tên, Home, End đi qua các ngày trong tháng', async () => {
    const user = userEvent.setup()
    renderCalendar()

    await user.tab() // Tháng trước
    await user.tab() // lưới (Tháng sau bị tắt)
    expect(cell(/^5 tháng 12/)).toHaveFocus()
    expect(cell(/^5 tháng 12/)).toHaveAttribute('tabindex', '0')

    await user.keyboard('{ArrowRight}')
    expect(cell(/^6 tháng 12/)).toHaveFocus()
    await user.keyboard('{ArrowDown}')
    expect(cell(/^13 tháng 12/)).toHaveFocus()
    await user.keyboard('{Home}')
    expect(cell(/^7 tháng 12/)).toHaveFocus()
    await user.keyboard('{End}')
    expect(cell(/^13 tháng 12/)).toHaveFocus()
    await user.keyboard('{ArrowUp}{ArrowUp}{ArrowUp}')
    expect(cell(/^1 tháng 12/)).toHaveFocus()
    await user.keyboard('{ArrowLeft}')
    expect(cell(/^1 tháng 12/)).toHaveFocus()
    expect(screen.getAllByRole('gridcell').filter((c) => c.tabIndex === 0)).toHaveLength(1)
  })

  it('Page Up / Page Down và nút chuyển tháng; không sang tháng sau tháng hiện tại', async () => {
    const user = userEvent.setup()
    const onMonthChange = renderCalendar()

    await user.click(screen.getByRole('button', { name: 'Tháng trước' }))
    expect(onMonthChange).toHaveBeenLastCalledWith('2026-11')

    cell(/^5 tháng 12/).focus()
    await user.keyboard('{PageUp}')
    expect(onMonthChange).toHaveBeenLastCalledWith('2026-11')
    onMonthChange.mockClear()
    await user.keyboard('{PageDown}')
    expect(onMonthChange).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: 'Tháng sau' })).toBeDisabled()
  })

  it('chuyển tháng bằng Page Up giữ focus trong lưới của tháng mới; qua năm đúng', async () => {
    const user = userEvent.setup()
    function Harness() {
      const [month, setMonth] = useState('2026-01')
      return (
        <StudyCalendar
          title="Lịch học tập"
          month={month}
          today="2026-12-05"
          studiedDates={[]}
          studiedDays={0}
          totalDays={31}
          onMonthChange={setMonth}
        />
      )
    }
    render(<Harness />)

    cell(/^1 tháng 1, 2026/).focus()
    await user.keyboard('{PageUp}')
    expect(screen.getByRole('grid', { name: 'Tháng 12, 2025' })).toBeInTheDocument()
    expect(cell(/^1 tháng 12, 2025/)).toHaveFocus()
    await user.keyboard('{PageDown}')
    expect(screen.getByRole('grid', { name: 'Tháng 1, 2026' })).toBeInTheDocument()
  })
})
