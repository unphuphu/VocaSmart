import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { lesson, lessonDetail, lessonHandlers } from '@/test/lessonHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const summary = lesson(20, { title: 'Máy tính & Internet · Bưu điện & gửi hàng', wordCount: 2, dueCount: 2 })
const detail = lessonDetail(summary, { prevSession: 1, nextSession: 23 })

function setup() {
  const api = lessonHandlers([summary], { 20: detail })
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

describe('LessonDetailPage', () => {
  it('hiện từ theo chủ đề, ngữ pháp có bài học chi tiết và thì đã học', async () => {
    setup()
    renderApp('/lessons/20')

    expect(await screen.findByRole('heading', { level: 2, name: 'Máy tính & Internet · Bưu điện & gửi hàng' })).toBeInTheDocument()
    const it = screen.getByRole('region', { name: 'Từ vựng chủ đề Máy tính & Internet' })
    expect(within(it).getByText('laptop')).toHaveAttribute('lang', 'en')
    expect(within(it).getByText('máy tính xách tay')).toBeInTheDocument()
    expect(within(it).getByText('This is a laptop.')).toBeInTheDocument()
    expect(within(it).getByRole('link', { name: /Mở danh mục/ })).toHaveAttribute('href', '/categories/cat-it')
    expect(screen.getByRole('region', { name: 'Từ vựng chủ đề Bưu điện & gửi hàng' })).toBeInTheDocument()

    const grammar = screen.getByRole('region', { name: 'Ngữ pháp' })
    expect(within(grammar).getByRole('heading', { name: 'Vị trí trạng từ' })).toBeInTheDocument()
    const lessonBody = within(grammar).getByRole('region', { name: 'Bài học chi tiết' })
    expect(within(lessonBody).getByText("I haven't received it yet.")).toHaveAttribute('lang', 'en')

    const tenses = screen.getByRole('region', { name: 'Thì đã học trong buổi' })
    expect(within(tenses).getByRole('link', { name: /Quá khứ đơn/ })).toHaveAttribute(
      'href',
      '/grammar/00000000-0000-4000-a000-000000000005',
    )

    const toc = screen.getByRole('navigation', { name: 'Mục lục buổi học' })
    expect(within(toc).getByRole('link', { name: 'Máy tính & Internet' })).toBeInTheDocument()
    expect(within(toc).getByRole('link', { name: 'Vị trí trạng từ' })).toBeInTheDocument()
  })

  it('có nút chuyển sang buổi trước và buổi sau', async () => {
    setup()
    renderApp('/lessons/20')

    const pager = await screen.findByRole('navigation', { name: 'Chuyển buổi học' })
    expect(within(pager).getByRole('link', { name: 'Buổi trước: Buổi 1' })).toHaveAttribute('href', '/lessons/1')
    expect(within(pager).getByRole('link', { name: 'Buổi sau: Buổi 23' })).toHaveAttribute('href', '/lessons/23')
  })

  it('đổi trạng thái buổi lưu ngay', async () => {
    const api = setup()
    renderApp('/lessons/20')
    const user = userEvent.setup()

    const group = await screen.findByRole('group', { name: 'Trạng thái buổi học' })
    await user.click(within(group).getByRole('button', { name: 'Đã học' }))

    await waitFor(() => expect(api.statusCalls).toEqual([{ session: 20, status: 'DONE' }]))
    expect(within(group).getByRole('button', { name: /Đã học/ })).toHaveAttribute('aria-pressed', 'true')
  })

  it('Ôn bằng Flashcard tạo phiên phạm vi LESSON rồi mở màn Kiểm tra', async () => {
    const api = setup()
    const { router } = renderApp('/lessons/20')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ôn bằng Flashcard' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/review'))
    expect(api.reviewBodies[0]).toEqual({ mode: 'FLASHCARD', scope: 'LESSON', categoryId: null, lessonId: 'lesson-20' })
  })

  it('xóa buổi sau khi xác nhận rồi về danh sách', async () => {
    const api = setup()
    const { router } = renderApp('/lessons/20')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa buổi' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa Buổi 20?' })
    expect(dialog).toHaveTextContent('Từ vựng và cấu trúc ngữ pháp vẫn giữ nguyên')
    await user.click(within(dialog).getByRole('button', { name: 'Xóa buổi' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/lessons'))
    expect(api.deleted).toEqual([20])
  })

  it('buổi chưa nhập hiện trạng thái không tìm thấy', async () => {
    setup()
    renderApp('/lessons/5')

    expect(await screen.findByRole('heading', { name: 'Chưa có bài học Buổi 5' })).toBeInTheDocument()
  })
})
