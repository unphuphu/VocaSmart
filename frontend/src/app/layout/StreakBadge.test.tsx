import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { ME, signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers } from '@/test/categoryHandlers'
import { renderApp } from '@/test/renderApp'
import { reviewHandlers } from '@/test/reviewHandlers'
import { server } from '@/test/server'

/** `/auth/me` trả streak do hàm truyền vào quyết định, để mô phỏng backend tính lại sau mỗi thao tác. */
function meWithStreak(streak: () => number) {
  server.use(http.get('/api/v1/auth/me', () => HttpResponse.json({ ...ME, streak: streak() })))
}

/** Viên streak, tìm qua số ngày hiển thị. */
async function findBadge(days: number) {
  return (await screen.findByText(`${days} ngày`)).closest('p')!
}

describe('StreakBadge', () => {
  it('hiện số ngày học liên tiếp từ /auth/me trên Topbar, có nhãn cho trình đọc màn hình', async () => {
    server.use(...signedInHandlers())
    renderApp('/')

    const badge = await findBadge(3)
    expect(badge.closest('header')).toBeInTheDocument()
    expect(badge).toHaveTextContent('Chuỗi ngày học liên tiếp: 3 ngày')
    expect(within(badge).getByText('local_fire_department')).toHaveAttribute('aria-hidden', 'true')
    expect(within(badge).getByText('local_fire_department')).toHaveClass('icon-filled', 'text-accent')
    expect(within(badge).getByText('3 ngày')).toHaveClass('font-mono', 'tabular-nums')
  })

  it('chưa học ngày nào thì hiện 0 ngày; có cả ở Topbar biến thể quay lại', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers([]).handlers)
    meWithStreak(() => 0)
    renderApp('/categories/new')

    const badge = await findBadge(0)
    expect(within(badge.closest('header')!).getByRole('link', { name: /^Quay lại/ })).toBeInTheDocument()
  })

  it('thêm từ xong thì gọi lại /auth/me và streak cập nhật ngay', async () => {
    const travel = category({ name: 'Du lịch' })
    const api = categoryHandlers([travel])
    server.use(...signedInHandlers(), ...api.handlers)
    meWithStreak(() => (api.words.length > 0 ? 1 : 0))
    renderApp(`/categories/${travel.id}`)
    const user = userEvent.setup()

    await findBadge(0)
    await user.click(screen.getByRole('button', { name: 'Thêm từ mới' }))
    const dialog = await screen.findByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    expect(await within(dialog).findByLabelText('Danh mục')).toHaveValue(travel.id)
    await user.type(within(dialog).getByLabelText('Từ tiếng Anh'), 'airport')
    await user.type(within(dialog).getByLabelText('Nghĩa tiếng Việt'), 'sân bay')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu từ mới' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(await findBadge(1)).toHaveTextContent('Chuỗi ngày học liên tiếp: 1 ngày')
  })

  it('trả lời một câu ôn xong thì streak cập nhật ngay, không chờ hết phiên', async () => {
    const api = reviewHandlers({
      words: [
        { term: 'airport', meaning: 'sân bay' },
        { term: 'hotel', meaning: 'khách sạn' },
      ],
    })
    server.use(...signedInHandlers(), ...api.handlers)
    meWithStreak(() => (api.answers.length > 0 ? 1 : 0))
    renderApp('/review?mode=daily')
    const user = userEvent.setup()

    await findBadge(0)
    await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))
    await user.type(await screen.findByLabelText('Điền nghĩa tiếng Việt'), 'sân bay{Enter}')
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Chính xác'))

    expect(await findBadge(1)).toBeInTheDocument()
    expect(screen.getByText('1 / 2')).toBeVisible()
  })
})
