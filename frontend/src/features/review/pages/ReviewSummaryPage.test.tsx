import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { reviewHandlers, type FakeWord } from '@/test/reviewHandlers'
import { server } from '@/test/server'

const WORDS: FakeWord[] = [
  { term: 'streamline', meaning: 'tinh gọn' },
  { term: 'feasible', meaning: 'khả thi' },
  { term: 'mitigate', meaning: 'giảm nhẹ' },
]

function setup(options: Parameters<typeof reviewHandlers>[0]) {
  const api = reviewHandlers(options)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

describe('ReviewSummaryPage', () => {
  it('bảng Từ / Nghĩa / Nghĩa đã điền / Trạng thái có chữ, % đúng và lời động viên', async () => {
    const api = setup({ words: WORDS, active: { mode: 'DAILY', scope: 'DUE_TODAY', outcomes: [true, false, false] } })
    renderApp(`/review/sessions/${api.sessions[0]!.id}/summary`)

    expect(await screen.findByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })).toBeVisible()
    expect(await screen.findByText('Chế độ: Kiểm tra từ mới theo ngày • Hoàn thành 3 / 3 từ')).toBeVisible()
    const table = screen.getByRole('table')
    expect(within(table).getAllByRole('columnheader').map((th) => th.textContent)).toEqual([
      'Từ đã kiểm tra',
      'Nghĩa của từ',
      'Nghĩa đã điền',
      'Trạng thái',
    ])
    const rows = within(table).getAllByRole('row').slice(1)
    expect(rows.map((row) => row.textContent)).toEqual([
      'streamlinetinh gọntinh gọncheckĐúng',
      'feasiblekhả thikhông biếtcloseSai',
      'mitigategiảm nhẹkhông biếtcloseSai',
    ])
    expect(screen.getByText('33% đúng')).toBeVisible()
    expect(screen.getByRole('progressbar', { name: 'Thông số kết quả' })).toHaveAttribute('aria-valuenow', '33')
    expect(screen.getByText('Bạn đã nắm chắc 1 từ. Hãy ôn lại 2 từ còn nhầm lẫn để ghi nhớ lâu hơn.')).toBeVisible()
    expect(screen.getByRole('link', { name: 'Quay lại Kiểm tra từ mới' })).toHaveAttribute('href', '/review?mode=daily')
    // Ghi chú hộp Leitner chỉ dành cho Flashcard.
    expect(screen.queryByText(/chỉ đưa từ lên một hộp/)).not.toBeInTheDocument()
  })

  it('Ôn lại N từ sai tạo phiên mới chỉ gồm các từ sai rồi về màn Kiểm tra', async () => {
    const api = setup({ words: WORDS, active: { mode: 'DAILY', scope: 'DUE_TODAY', outcomes: [true, false, false] } })
    const { router } = renderApp(`/review/sessions/${api.sessions[0]!.id}/summary`)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ôn lại 2 từ sai' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/review?mode=daily'))
    expect(await screen.findByText('1 / 2')).toBeVisible()
    expect(screen.getByLabelText('Điền nghĩa tiếng Việt')).toBeVisible()
    expect(screen.getByText('feasible')).toBeVisible()
    expect(api.sessions).toHaveLength(2)
    expect(api.sessions[1]!.items.map((item) => item.word.term)).toEqual(['feasible', 'mitigate'])
  })

  it('không có từ sai thì ẩn nút ôn lại; Flashcard hiện mức tự chấm', async () => {
    const api = setup({ words: WORDS.slice(0, 1), active: { mode: 'FLASHCARD', scope: 'DUE_TODAY', outcomes: [true] } })
    api.sessions[0]!.items[0]!.flashcardRating = 'MASTERED'
    renderApp(`/review/sessions/${api.sessions[0]!.id}/summary`)

    expect(await screen.findByRole('columnheader', { name: 'Mức tự chấm' })).toBeVisible()
    expect(screen.getByRole('row', { name: /streamline/ })).toHaveTextContent('Đã thuộc')
    expect(screen.queryByRole('button', { name: /Ôn lại/ })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Bắt đầu lượt mới' })).toHaveAttribute('href', '/review?mode=flashcard')
    expect(screen.getByText('Tuyệt vời! Bạn đã trả lời đúng cả 1 từ. Hãy giữ nhịp ôn tập mỗi ngày.')).toBeVisible()
    expect(
      screen.getByText('Mức “Đã thuộc” chỉ đưa từ lên một hộp ôn tập. Từ được tính là Đã thuộc trong danh mục khi lên tới hộp 3.'),
    ).toBeVisible()
  })

  it('phiên dở: từ chưa làm không lộ nghĩa và ghi "Chưa làm"', async () => {
    const api = setup({ words: WORDS, active: { mode: 'WEEKLY', scope: 'ALL', outcomes: [false] } })
    renderApp(`/review/sessions/${api.sessions[0]!.id}/summary`)

    const row = await screen.findByRole('row', { name: /feasible/ })
    expect(row).toHaveTextContent('feasible——scheduleChưa làm')
    expect(screen.queryByText('khả thi')).not.toBeInTheDocument()
  })

  it('phiên không tồn tại thì báo lỗi', async () => {
    setup({ words: WORDS })
    renderApp('/review/sessions/khong-co/summary')

    expect(await screen.findByRole('alert')).toBeVisible()
  })
})
