import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { lesson, lessonDetail, lessonHandlers, practiceHandlers, practiceSet } from '@/test/lessonHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const summary = lesson(20, { title: 'Máy tính & Internet · Bưu điện & gửi hàng', wordCount: 45 })

function setup(set = practiceSet(), answers?: number[], staleFrom?: number) {
  const lessons = lessonHandlers([summary], { 20: lessonDetail(summary) })
  const practice = practiceHandlers(set, answers, staleFrom)
  server.use(...signedInHandlers(), ...lessons.handlers, ...practice.handlers)
  return practice
}

async function startPractice(user: ReturnType<typeof userEvent.setup>) {
  await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))
  return screen.findByRole('region', { name: /Câu 1 \/ 3/ })
}

describe('LessonPracticePage', () => {
  it('chọn số câu rồi bắt đầu, chấm từng câu ở server và hiện đáp án kèm câu ví dụ', async () => {
    const api = setup()
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()

    expect(await screen.findByText(/Trắc nghiệm trên 45 từ/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '20 câu' }))
    await startPractice(user)
    expect(api.createBodies).toEqual([{ count: 20 }])

    expect(screen.getByText('Chọn nghĩa đúng')).toBeInTheDocument()
    expect(screen.getByText('laptop')).toHaveAttribute('lang', 'en')
    const options = screen.getByRole('group', { name: 'Các phương án' })
    await user.click(within(options).getByRole('button', { name: /bưu kiện/ }))

    expect(await screen.findByText('Chưa đúng')).toBeInTheDocument()
    expect(screen.getByText('My laptop battery is dead.')).toBeInTheDocument()
    expect(api.checkBodies).toEqual([{ seed: 777, count: 10, index: 0, choice: 0 }])
    for (const button of within(options).getAllByRole('button')) expect(button).toBeDisabled()
    expect(screen.getByRole('button', { name: /Câu tiếp theo/ })).toHaveFocus()
  })

  it('dùng phím 1–4 để chọn, Enter để sang câu sau, cuối bộ có điểm và từ làm sai', async () => {
    setup()
    const { router } = renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await startPractice(user)

    await user.keyboard('2')
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    await user.keyboard('{Enter}')

    expect(await screen.findByRole('region', { name: /Câu 2 \/ 3/ })).toBeInTheDocument()
    expect(screen.getByText('The ___ is still on the way.')).toBeInTheDocument()
    await user.keyboard('1')
    expect(await screen.findByText('Chưa đúng')).toBeInTheDocument()
    await user.keyboard('{Enter}')

    const third = await screen.findByRole('region', { name: /Câu 3 \/ 3/ })
    expect(within(third).getByText('Nghe và chọn nghĩa đúng')).toBeInTheDocument()
    expect(within(third).queryByText('keyboard')).not.toBeInTheDocument()
    expect(within(third).getByText('Từ được ẩn, hãy nghe')).toBeInTheDocument()
    await user.keyboard('1')
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Xem kết quả/ }))

    expect(await screen.findByRole('heading', { name: 'Kết quả luyện tập' })).toBeInTheDocument()
    expect(screen.getByText('Bạn đúng 2 / 3 câu')).toBeInTheDocument()
    expect(screen.getByText('66%')).toBeInTheDocument()
    const mistakes = screen.getByRole('list', { name: 'Từ làm sai' })
    expect(within(mistakes).getByText('parcel')).toBeInTheDocument()
    expect(within(mistakes).queryByText('laptop')).not.toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Về buổi học' }))
    expect(currentUrl(router)).toBe('/lessons/20')
  })

  it('buổi ít từ hiện trạng thái trống', async () => {
    setup(practiceSet({ wordCount: 2, questions: [] }))
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))

    expect(await screen.findByText('Chưa đủ từ để luyện tập')).toBeInTheDocument()
  })

  it('từ của buổi đổi giữa chừng thì báo và cho bắt đầu bộ mới', async () => {
    const api = setup(practiceSet(), undefined, 0)
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await startPractice(user)

    await user.keyboard('1')
    expect(await screen.findByRole('alert')).toHaveTextContent('Từ của buổi vừa thay đổi')
    await user.click(within(screen.getByRole('alert')).getByRole('button', { name: 'Luyện lại' }))
    expect(api.createBodies).toHaveLength(2)
  })

  it('buổi chưa nhập hiện 404', async () => {
    setup()
    renderApp('/lessons/21/practice')

    expect(await screen.findByText('Chưa có bài học Buổi 21')).toBeInTheDocument()
  })

  it('chi tiết buổi có nút Luyện tập', async () => {
    setup()
    renderApp('/lessons/20')

    expect(await screen.findByRole('link', { name: 'Luyện tập' })).toHaveAttribute('href', '/lessons/20/practice')
  })
})
