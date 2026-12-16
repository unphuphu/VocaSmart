import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { lesson, lessonHandlers } from '@/test/lessonHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const lessons = [
  lesson(1, { title: 'Giới thiệu bản thân', status: 'DONE', masteredPercent: 100, dueCount: 0 }),
  lesson(20, { title: 'Máy tính & Internet · Bưu điện & gửi hàng', wordCount: 45, grammarCount: 1 }),
  lesson(23, { title: 'Du lịch bụi & cắm trại', status: 'IN_PROGRESS' }),
]

function setup(items = lessons) {
  server.use(...signedInHandlers(), ...lessonHandlers(items).handlers)
}

describe('LessonsPage', () => {
  it('khối Lộ trình hiện buổi đang học, tiến độ và nút xem lại / nhập buổi tiếp theo', async () => {
    setup()
    renderApp('/lessons')

    const roadmap = await screen.findByRole('region', { name: 'Đang học: Buổi 23 / 90' })
    expect(within(roadmap).getByText('Du lịch bụi & cắm trại')).toBeInTheDocument()
    expect(within(roadmap).getByRole('progressbar', { name: 'Tiến độ lộ trình' })).toHaveAttribute('aria-valuenow', '1')
    expect(within(roadmap).getByText('Đã học 1/90 buổi')).toBeInTheDocument()
    expect(within(roadmap).getByRole('link', { name: 'Xem lại Buổi 23' })).toHaveAttribute('href', '/lessons/23')
    expect(within(roadmap).getByRole('link', { name: 'Nhập Buổi 24' })).toHaveAttribute('href', '/import')
  })

  it('thẻ buổi theo thứ tự, có số từ, % đã thuộc, trạng thái và thẻ mờ cho buổi chưa nhập', async () => {
    setup()
    renderApp('/lessons')

    const list = await screen.findByRole('list', { name: 'Danh sách buổi học' })
    const cards = within(list).getAllByRole('link')
    expect(cards.map((card) => card.getAttribute('href'))).toEqual(['/lessons/1', '/lessons/20', '/lessons/23'])
    const session20 = within(list).getByRole('link', { name: 'Mở Buổi 20: Máy tính & Internet · Bưu điện & gửi hàng' })
    expect(within(session20).getByText('45 từ · 1 cấu trúc')).toBeInTheDocument()
    expect(within(session20).getByText('2 từ cần ôn hôm nay')).toBeInTheDocument()
    expect(within(session20).getByText('Chưa học')).toBeInTheDocument()
    expect(within(list).getByText('Buổi 2')).toBeInTheDocument()
    expect(within(list).getByText('Buổi 22')).toBeInTheDocument()
    expect(within(list).getAllByText('Chưa nhập')).toHaveLength(20)
  })

  it('chip lọc chỉ hiện buổi đúng trạng thái và bỏ thẻ chưa nhập', async () => {
    setup()
    renderApp('/lessons')
    const user = userEvent.setup()

    const filters = await screen.findByRole('group', { name: 'Lọc buổi học theo trạng thái' })
    expect(within(filters).getByRole('button', { name: 'Đã học (1)' })).toBeInTheDocument()
    await user.click(within(filters).getByRole('button', { name: 'Đã học (1)' }))

    const list = await screen.findByRole('list', { name: 'Danh sách buổi học' })
    await screen.findByRole('button', { name: /Đã học \(1\)/, pressed: true })
    expect(within(list).getAllByRole('link').map((card) => card.getAttribute('href'))).toEqual(['/lessons/1'])
    expect(within(list).queryByText('Chưa nhập')).not.toBeInTheDocument()
  })

  it('chưa có buổi nào thì hiện trạng thái trống có nút nhập', async () => {
    setup([])
    renderApp('/lessons')

    expect(await screen.findByRole('heading', { name: 'Chưa có buổi học nào' })).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: 'Nhập bài học' }).length).toBeGreaterThan(0)
  })

  it('menu trái có mục Bài học', async () => {
    setup()
    renderApp('/lessons')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    expect(within(nav).getByRole('link', { name: 'Bài học' })).toHaveAttribute('href', '/lessons')
  })
})
