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
    // Từ không có câu ví dụ thì nút Gợi ý bị khóa.
    expect(screen.getByRole('button', { name: 'Gợi ý' })).toBeDisabled()

    await user.type(screen.getByLabelText('Điền nghĩa tiếng Việt'), 'nhà hàng{Enter}')
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Sai rồi! Nghĩa của từ là: khách sạn'))
    expect(screen.getByText('50% đúng')).toBeVisible()

    await user.click(screen.getByRole('button', { name: 'Từ tiếp theo' }))
    await waitFor(() => expect(currentUrl(router)).toBe(`/review/sessions/${api.sessions[0]!.id}/summary`))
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
    expect(screen.getByRole('link', { name: 'Thêm từ mới' })).toHaveAttribute('href', '/words/new')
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
})
