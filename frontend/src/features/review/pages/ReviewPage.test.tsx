import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { reviewHandlers, type FakeWord } from '@/test/reviewHandlers'
import { server } from '@/test/server'

const WORDS: FakeWord[] = [
  { term: 'airport', meaning: 'sân bay, phi trường', example: 'Meet me at the airport.' },
  { term: 'hotel', meaning: 'khách sạn' },
]

function setup(options: Parameters<typeof reviewHandlers>[0]) {
  const api = reviewHandlers(options)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

describe('ReviewPage', () => {
  it('Topbar theo review-daily.html: tiêu đề, phụ đề và nút Thêm từ mới', async () => {
    setup({ words: WORDS })
    renderApp('/review?mode=daily')

    expect(await screen.findByRole('heading', { level: 1, name: 'Kiểm tra từ mới & Flashcard' })).toBeVisible()
    expect(screen.getByText('Ôn tập chủ động theo ngày, tuần, ngẫu nhiên hoặc theo danh mục')).toBeVisible()
    expect(screen.getAllByRole('link', { name: 'Thêm từ mới' })[0]).toHaveAttribute('href', '/words/new')
  })

  it('gõ nghĩa: đúng, sai, gợi ý, thống kê và hết phiên thì sang Tổng hợp', async () => {
    const api = setup({ words: WORDS })
    const { router } = renderApp('/review?mode=daily')
    const user = userEvent.setup()

    expect(await screen.findByText('Phiên này có 2 từ. Gõ nghĩa tiếng Việt của từng từ rồi nhấn Kiểm tra.')).toBeVisible()
    await user.click(screen.getByRole('button', { name: 'Bắt đầu' }))

    expect(await screen.findByText('airport')).toBeVisible()
    expect(screen.getByText('1 / 2')).toBeVisible()
    const input = screen.getByLabelText('Điền nghĩa tiếng Việt')
    expect(input).toHaveFocus()

    await user.click(screen.getByRole('button', { name: 'Gợi ý' }))
    expect(screen.getByText('Ví dụ: "Meet me at the airport."')).toBeVisible()

    await user.type(input, 'San bay{Enter}')
    const status = await screen.findByRole('status')
    await waitFor(() => expect(status).toHaveTextContent('Chính xác'))
    expect(status).toHaveTextContent('Chuyển sau 3s')
    expect(input).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Kiểm tra' })).toBeDisabled()
    expect(screen.getByText('100% đúng')).toBeVisible()
    expect(api.answers).toEqual([{ itemId: api.sessions[0]!.items[0]!.itemId, answerText: 'San bay' }])

    const next = screen.getByRole('button', { name: 'Từ tiếp theo' })
    expect(next).toHaveFocus()
    await user.click(next)
    expect(await screen.findByText('hotel')).toBeVisible()
    expect(screen.getByText('2 / 2')).toBeVisible()
    // Từ không có câu ví dụ thì nút Gợi ý bị khóa, đổi sang màu trung tính và ghi rõ lý do.
    const hint = screen.getByRole('button', { name: 'Gợi ý' })
    expect(hint).toBeDisabled()
    expect(hint).toHaveAccessibleDescription('Từ này chưa có câu ví dụ')
    expect(screen.getByText('Từ này chưa có câu ví dụ')).toBeVisible()
    expect(hint).toHaveClass('text-on-surface-variant')
    expect(hint).not.toHaveClass('text-primary')

    await user.type(screen.getByLabelText('Điền nghĩa tiếng Việt'), 'nhà hàng{Enter}')
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Sai rồi! Nghĩa của từ là: khách sạn'))
    expect(screen.getByText('50% đúng')).toBeVisible()

    await user.click(screen.getByRole('button', { name: 'Từ tiếp theo' }))
    await waitFor(() => expect(currentUrl(router)).toBe(`/review/sessions/${api.sessions[0]!.id}/summary`))
  })

  it('ô trống thì Kiểm tra bị tắt, Enter không gửi; "Không biết" gửi câu trả lời rỗng và tính là sai', async () => {
    const api = setup({ words: WORDS })
    renderApp('/review?mode=daily')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))
    const input = await screen.findByLabelText('Điền nghĩa tiếng Việt')
    const check = screen.getByRole('button', { name: 'Kiểm tra' })
    expect(check).toBeDisabled()

    await user.type(input, '   {Enter}')
    expect(check).toBeDisabled()
    expect(api.answers).toEqual([])
    expect(screen.queryByText('Chính xác')).not.toBeInTheDocument()

    await user.type(input, 'sân')
    expect(check).toBeEnabled()
    await user.clear(input)
    expect(check).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Không biết' }))
    await waitFor(() =>
      expect(screen.getByRole('status')).toHaveTextContent('Sai rồi! Nghĩa của từ là: sân bay, phi trường'),
    )
    expect(api.answers).toEqual([{ itemId: api.sessions[0]!.items[0]!.itemId, answerText: '' }])
    expect(screen.queryByRole('button', { name: 'Không biết' })).not.toBeInTheDocument()
    expect(screen.getByText('0% đúng')).toBeVisible()
  })

  it('tải lại trang giữa phiên quay về đúng câu đang làm', async () => {
    setup({
      words: [...WORDS, { term: 'ticket', meaning: 'vé' }],
      active: { mode: 'WEEKLY', scope: 'ALL', answered: 1 },
    })
    renderApp('/review')

    expect(await screen.findByText('hotel')).toBeVisible()
    expect(screen.getByText('2 / 3')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Theo tuần' })).toHaveAttribute('aria-pressed', 'true')
    expect(within(screen.getByRole('region', { name: 'Từ tiếp theo' })).getByText('ticket')).toBeVisible()
  })

  it('phạm vi rỗng hiện "Thêm từ mới" và "Chọn phạm vi khác"', async () => {
    setup({ words: [] })
    renderApp('/review?mode=random')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))
    expect(await screen.findByRole('heading', { name: 'Không có từ nào trong phạm vi này' })).toBeVisible()
    const stage = screen.getByRole('heading', { name: 'Không có từ nào trong phạm vi này' }).parentElement!
    expect(within(stage).getByRole('link', { name: 'Thêm từ mới' })).toHaveAttribute('href', '/words/new')
    await user.click(screen.getByRole('button', { name: 'Chọn phạm vi khác' }))
    expect(await screen.findByRole('button', { name: 'Bắt đầu' })).toBeVisible()
  })

  it('chọn phạm vi trong ô Phạm vi rồi tạo phiên với phạm vi đó', async () => {
    const api = setup({ words: WORDS })
    renderApp('/review?mode=daily')
    const user = userEvent.setup()

    const select = await screen.findByLabelText('Phạm vi:')
    expect(within(select).getByRole('group', { name: 'Đến hạn ôn hôm nay' })).toBeInTheDocument()
    await user.selectOptions(select, 'DUE_TODAY:cat-travel')
    await user.click(screen.getByRole('button', { name: 'Bắt đầu' }))

    await waitFor(() =>
      expect(api.created).toEqual([{ mode: 'DAILY', scope: 'DUE_TODAY', categoryId: 'cat-travel' }]),
    )
  })

  it('Theo danh mục: chọn danh mục rồi nhấn Đồng ý', async () => {
    const api = setup({ words: WORDS })
    renderApp('/review?mode=category')
    const user = userEvent.setup()

    expect(await screen.findByRole('heading', { name: 'Chọn danh mục muốn kiểm tra' })).toBeVisible()
    expect(screen.queryByLabelText('Phạm vi:')).not.toBeInTheDocument()
    const select = screen.getByLabelText('Chọn danh mục từ mới')
    expect(within(select).getAllByRole('option').map((o) => o.textContent)).toEqual([
      'Du lịch (2 từ)',
      'Công sở (0 từ)',
    ])
    await user.click(screen.getByRole('button', { name: 'Đồng ý' }))

    expect(await screen.findByText('Kiểm tra từ mới theo danh mục')).toBeVisible()
    expect(api.created).toEqual([{ mode: 'CATEGORY', scope: 'CATEGORY', categoryId: 'cat-travel' }])
  })

  it('đổi chế độ cập nhật URL và về bước chọn phạm vi', async () => {
    setup({ words: WORDS })
    const { router } = renderApp('/review?mode=daily')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Theo tuần' }))
    expect(currentUrl(router)).toBe('/review?mode=weekly')
    expect(screen.getByRole('heading', { name: 'Kiểm tra từ mới theo tuần' })).toBeVisible()
    expect(await screen.findByRole('option', { name: 'Thêm hoặc làm sai trong 7 ngày qua (2 từ)' })).toBeInTheDocument()
  })

  it('Flashcard: lật thẻ và tự chấm hoàn toàn bằng bàn phím; panel khớp kết quả backend', async () => {
    const api = setup({
      words: [
        {
          term: 'streamline',
          meaning: 'tinh gọn',
          partOfSpeech: 'VERB',
          categoryName: 'Công sở',
          example: 'We need to streamline the workflow.',
          exampleMeaning: 'Chúng ta cần tinh gọn quy trình.',
        },
        { term: 'deadline', meaning: 'hạn chót' },
        { term: 'meeting', meaning: 'cuộc họp' },
      ],
    })
    renderApp('/review?mode=flashcard')
    const user = userEvent.setup()

    expect(await screen.findByText('Phiên này có 3 thẻ. Lật thẻ để xem nghĩa rồi tự chấm mức độ nhớ.')).toBeVisible()
    screen.getByRole('button', { name: 'Bắt đầu' }).focus()
    await user.keyboard('{Enter}')

    expect(await screen.findByText('streamline')).toBeVisible()
    expect(screen.getByText('Công sở • Động từ')).toBeVisible()
    expect(screen.queryByText('tinh gọn')).not.toBeInTheDocument()
    const flip = screen.getByRole('button', { name: 'Lật thẻ xem nghĩa' })
    expect(flip).toHaveFocus()
    // Hai mặt dùng chung chiều cao tối thiểu để các nút chấm không dịch chuyển khi lật (UI-01).
    expect(screen.getByTestId('flashcard-face')).toHaveClass('min-h-44')
    await user.keyboard('{Enter}')
    expect(screen.getByTestId('flashcard-face')).toHaveClass('min-h-44')
    expect(screen.getByText('tinh gọn')).toBeVisible()
    // Mặt sau không lặp lại dòng từ như Stitch (UI-C): từ đã có ở mặt trước.
    expect(within(screen.getByTestId('flashcard-face')).queryByText('streamline')).not.toBeInTheDocument()
    expect(screen.getByText('“We need to streamline the workflow.”')).toBeVisible()
    expect(screen.getByText('Chúng ta cần tinh gọn quy trình.')).toBeVisible()

    await user.tab()
    expect(screen.getByRole('button', { name: 'Chưa nhớ' })).toHaveFocus()
    await user.tab()
    await user.tab()
    expect(screen.getByRole('button', { name: 'Đã thuộc' })).toHaveFocus()
    await user.keyboard('{Enter}')

    // Thẻ mới bắt đầu ở mặt trước, focus về nút lật.
    expect(await screen.findByText('deadline')).toBeVisible()
    expect(screen.getByRole('button', { name: 'Lật thẻ xem nghĩa' })).toHaveFocus()
    expect(screen.getByText('2 / 3')).toBeVisible()
    const stats = screen.getByRole('region', { name: 'Kết quả phiên học' })
    expect(stats).toHaveTextContent('100% đúng')
    expect(stats).toHaveTextContent('Đã thuộc0Cần ôn1Chưa nhớ0')
    expect(api.answers).toEqual([{ itemId: api.sessions[0]!.items[0]!.itemId, flashcardRating: 'MASTERED' }])

    await user.click(screen.getByRole('button', { name: 'Chưa nhớ' }))
    expect(await screen.findByText('meeting')).toBeVisible()
    expect(stats).toHaveTextContent('50% đúng')
    expect(stats).toHaveTextContent('Đã thuộc0Cần ôn1Chưa nhớ1')
    expect(within(screen.getByRole('region', { name: 'Từ tiếp theo' })).getByText('Đây là từ cuối cùng.')).toBeVisible()

    await user.click(screen.getByRole('button', { name: 'Cần ôn thêm' }))
    await waitFor(() => expect(api.sessions[0]!.status).toBe('COMPLETED'))
    // "Cần ôn thêm" không tính là đúng (Q16).
    expect(api.sessions[0]!.items[2]!.correct).toBe(false)
  })
})
