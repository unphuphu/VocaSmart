import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import type { PracticeFinishResult } from '@/features/lessons/api'
import { lesson, lessonDetail, lessonHandlers, mixedPracticeSet, practiceHandlers, practiceSet } from '@/test/lessonHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const summary = lesson(20, { title: 'Máy tính & Internet · Bưu điện & gửi hàng', wordCount: 45 })

function setup(
  set = practiceSet(),
  answers?: number[],
  staleFrom?: number,
  finishResult: Partial<PracticeFinishResult> = {},
) {
  const lessons = lessonHandlers([summary], { 20: lessonDetail(summary) })
  const practice = practiceHandlers(set, answers, staleFrom, finishResult)
  server.use(...signedInHandlers(), ...lessons.handlers, ...practice.handlers)
  return practice
}

async function startPractice(user: ReturnType<typeof userEvent.setup>, total = 3) {
  await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))
  return screen.findByRole('region', { name: new RegExp(`Câu 1 / ${total}`) })
}

describe('LessonPracticePage', () => {
  it('chọn số câu rồi bắt đầu, chấm từng câu ở server và hiện đáp án kèm câu ví dụ', async () => {
    const api = setup()
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()

    expect(await screen.findByText(/Ôn 45 từ/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /80 câu/ }))
    await startPractice(user)
    expect(api.createBodies).toEqual([{ count: 80 }])
    expect(screen.getByText(/đủ nội dung cho 3 câu/)).toBeInTheDocument()

    expect(screen.getByText('Chọn nghĩa đúng')).toBeInTheDocument()
    expect(screen.getByText('laptop')).toHaveAttribute('lang', 'en')
    const options = screen.getByRole('group', { name: 'Các phương án' })
    await user.click(within(options).getByRole('button', { name: /bưu kiện/ }))

    expect(await screen.findByText('Chưa đúng')).toBeInTheDocument()
    expect(screen.getByText('My laptop battery is dead.')).toBeInTheDocument()
    expect(api.checkBodies).toEqual([{ seed: 777, count: 50, index: 0, choice: 0 }])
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
    expect(await screen.findByText('Đúng từ 80% ở bộ từ 20 câu thì buổi tự chuyển sang Đã học.')).toBeInTheDocument()
    const groups = screen.getByRole('list', { name: 'Theo nhóm bài' })
    expect(within(groups).getByText('Nhận biết từ').nextSibling).toHaveTextContent('2 / 2')
    expect(within(groups).getByText('Vận dụng từ').nextSibling).toHaveTextContent('0 / 1')
    const mistakes = screen.getByRole('list', { name: 'Câu làm sai' })
    expect(within(mistakes).getByText('parcel')).toBeInTheDocument()
    expect(within(mistakes).queryByText('laptop')).not.toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Về buổi học' }))
    expect(currentUrl(router)).toBe('/lessons/20')
  })

  it('làm xong bộ thì nộp cả bộ để lưu điểm, báo khi buổi chuyển sang Đã học', async () => {
    const api = setup(practiceSet(), undefined, undefined, {
      correct: 3,
      percent: 100,
      passed: true,
      status: 'DONE',
      statusChanged: true,
    })
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await startPractice(user)

    for (const key of ['2', '1', '1']) {
      await user.keyboard(key)
      await screen.findByRole('button', { name: /Câu tiếp theo|Xem kết quả/ })
      await user.keyboard('{Enter}')
    }

    expect(await screen.findByText('Bạn đạt từ 80% nên Buổi 20 đã chuyển sang Đã học.')).toBeInTheDocument()
    expect(api.finishBodies).toEqual([
      {
        seed: 777,
        count: 50,
        answers: [
          { index: 0, choice: 1 },
          { index: 1, choice: 0 },
          { index: 2, choice: 0 },
        ],
      },
    ])
  })

  it('làm được bài Part 5, Part 2, gõ từ, nghe chép và xếp câu', async () => {
    const api = setup(mixedPracticeSet())
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await startPractice(user, 5)

    // Part 5: trắc nghiệm có lời giải.
    expect(screen.getByText('All ___ must sign the form.')).toBeInTheDocument()
    await user.keyboard('4')
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    expect(screen.getByText('Cần danh từ chỉ người.')).toBeInTheDocument()
    await user.keyboard('{Enter}')

    // Part 2: câu hỏi ẩn tới khi trả lời, chỉ có 3 phương án nên phím 4 không làm gì.
    const part2 = await screen.findByRole('region', { name: /Câu 2 \/ 5/ })
    expect(within(part2).queryByText('Where is the interview?')).not.toBeInTheDocument()
    expect(within(part2).getByText(/Câu hỏi được ẩn/)).toBeInTheDocument()
    await user.keyboard('4')
    expect(api.checkBodies).toHaveLength(1)
    await user.keyboard('2')
    expect(await screen.findByText('Chưa đúng')).toBeInTheDocument()
    expect(within(part2).getByText('Where is the interview?')).toBeInTheDocument()
    expect(screen.getByText('Đáp án: In room 5.')).toBeInTheDocument()
    await user.keyboard('{Enter}')

    // Gõ từ theo nghĩa: có gợi ý, Enter để kiểm tra; phím số không chọn gì.
    await screen.findByRole('region', { name: /Câu 3 \/ 5/ })
    expect(screen.getByText('Gợi ý: p_____')).toBeInTheDocument()
    const input = screen.getByRole('textbox', { name: 'Câu trả lời của bạn' })
    expect(input).toHaveFocus()
    await user.type(input, ' Parcel {Enter}')
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    expect(api.checkBodies.at(-1)).toEqual({ seed: 777, count: 20, index: 2, answer: ' Parcel ' })
    await user.keyboard('{Enter}')

    // Nghe chép: từ ẩn; bỏ qua thì chấm sai và hiện từ đúng.
    const dictation = await screen.findByRole('region', { name: /Câu 4 \/ 5/ })
    expect(within(dictation).queryByText('keyboard')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Bỏ qua' }))
    expect(await screen.findByText('Chưa đúng')).toBeInTheDocument()
    expect(api.checkBodies.at(-1)).toEqual({ seed: 777, count: 20, index: 3 })
    await user.keyboard('{Enter}')

    // Xếp câu: bấm từng mảnh, bấm lại để bỏ, đủ mảnh mới kiểm tra được.
    await screen.findByRole('region', { name: /Câu 5 \/ 5/ })
    const tokens = screen.getByRole('group', { name: 'Các từ để xếp' })
    const submit = screen.getByRole('button', { name: 'Kiểm tra' })
    for (const word of ['Please', 'the', 'sign']) await user.click(within(tokens).getByRole('button', { name: word }))
    expect(submit).toBeDisabled()
    await user.click(screen.getByRole('button', { name: 'Bỏ "the" khỏi câu' }))
    for (const word of ['the', 'contract', 'today.']) await user.click(within(tokens).getByRole('button', { name: word }))
    await user.click(submit)
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    expect(api.checkBodies.at(-1)?.answer).toBe('Please sign the contract today.')
    await user.click(screen.getByRole('button', { name: /Xem kết quả/ }))

    expect(await screen.findByText('Bạn đúng 3 / 5 câu')).toBeInTheDocument()
    const groups = screen.getByRole('list', { name: 'Theo nhóm bài' })
    expect(within(groups).getByText('Bài kiểu TOEIC').nextSibling).toHaveTextContent('1 / 2')
    expect(within(groups).getByText('Gõ từ và xếp câu').nextSibling).toHaveTextContent('2 / 3')
    const mistakes = screen.getByRole('list', { name: 'Câu làm sai' })
    expect(within(mistakes).getByText('Where is the interview?')).toBeInTheDocument()
    expect(within(mistakes).getByText('keyboard')).toBeInTheDocument()
  })

  it('buổi không có nội dung hiện trạng thái trống', async () => {
    setup(practiceSet({ wordCount: 2, questions: [] }))
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Bắt đầu' }))

    expect(await screen.findByText('Chưa đủ nội dung để luyện tập')).toBeInTheDocument()
  })

  it('từ của buổi đổi giữa chừng thì báo và cho bắt đầu bộ mới', async () => {
    const api = setup(practiceSet(), undefined, 0)
    renderApp('/lessons/20/practice')
    const user = userEvent.setup()
    await startPractice(user)

    await user.keyboard('1')
    expect(await screen.findByRole('alert')).toHaveTextContent('Nội dung của buổi vừa thay đổi')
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
