import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import type { GrammarTopic } from '@/features/grammar/api'
import { problem, signedInHandlers } from '@/test/authHandlers'
import { grammarHandlers, structure, tense } from '@/test/grammarHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const presentSimple = tense(1, {
  titleVi: 'Hiện tại đơn',
  titleEn: 'Present Simple',
  formula: 'S + V(s/es) + O',
  description: 'Diễn tả thói quen lặp lại.',
  example: 'She reviews new words every morning.\n(Cô ấy ôn từ mới mỗi buổi sáng.)',
  exampleEn: 'She reviews new words every morning.',
  exampleVi: 'Cô ấy ôn từ mới mỗi buổi sáng.',
  details: [
    '## Định nghĩa',
    'Thì hiện tại đơn diễn tả thói quen.',
    '## Cấu trúc',
    '| (+) S + V(s/es) + O',
    '- He, she, it thêm s/es.',
    '> She works in a bank.',
    '= Cô ấy làm việc ở ngân hàng.',
    '<img src=x onerror=alert(1)>',
  ].join('\n'),
})
const pastSimple = tense(5, { titleVi: 'Quá khứ đơn', titleEn: 'Past Simple' })
const conditional = structure({
  title: 'Câu điều kiện loại 2 (Second Conditional)',
  titleVi: 'Câu điều kiện loại 2',
  titleEn: 'Second Conditional',
  formula: 'If + S + V2/ed, S + would + V-inf',
  description: 'Giả định trái với hiện tại.',
  example: 'If I were you, I would study harder.\nNot parsed',
  exampleEn: 'If I were you, I would study harder.',
  exampleVi: null,
  status: 'REVIEWING',
})

function setup(initial: GrammarTopic[] = [presentSimple, pastSimple, conditional]) {
  const api = grammarHandlers(initial)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

const statusGroup = () => screen.getByRole('group', { name: 'Cập nhật trạng thái học' })

describe('GrammarDetailPage', () => {
  it('thì hệ thống hiện bài học chi tiết có mục lục, công thức, ví dụ EN/VI và chữ thuần', async () => {
    setup()
    renderApp(`/grammar/${presentSimple.id}`)

    const lesson = await screen.findByRole('region', { name: 'Bài học chi tiết' })
    const toc = within(lesson).getByRole('navigation', { name: 'Mục lục bài học' })
    expect(within(toc).getAllByRole('link').map((link) => link.textContent)).toEqual(['Định nghĩa', 'Cấu trúc'])
    expect(within(lesson).getByRole('heading', { level: 4, name: 'Cấu trúc' })).toBeInTheDocument()
    expect(within(lesson).getByText('Thì hiện tại đơn diễn tả thói quen.')).toBeInTheDocument()
    expect(within(lesson).getByText('(+) S + V(s/es) + O')).toBeInTheDocument()
    expect(within(lesson).getByText('He, she, it thêm s/es.').tagName).toBe('LI')
    expect(within(lesson).getByText('She works in a bank.')).toHaveAttribute('lang', 'en')
    expect(within(lesson).getByText('Cô ấy làm việc ở ngân hàng.')).toBeInTheDocument()
    // Nội dung chỉ là chữ: thẻ HTML không được dựng thành phần tử.
    expect(within(lesson).getByText('<img src=x onerror=alert(1)>')).toBeInTheDocument()
    expect(lesson.querySelector('img')).toBeNull()
  })

  it('cấu trúc cá nhân không có mục bài học chi tiết', async () => {
    setup()
    renderApp(`/grammar/${conditional.id}`)

    expect(await screen.findByRole('heading', { level: 2, name: conditional.title })).toBeInTheDocument()
    expect(screen.queryByRole('region', { name: 'Bài học chi tiết' })).not.toBeInTheDocument()
  })

  it('hiện đủ phân loại, trạng thái, tiêu đề, công thức, mô tả và ví dụ EN/VI của thì', async () => {
    setup()
    renderApp(`/grammar/${presentSimple.id}`)

    expect(await screen.findByRole('heading', { level: 2, name: 'Hiện tại đơn (Present Simple)' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Chi tiết cấu trúc ngữ pháp' })).toBeInTheDocument()
    expect(screen.getByText('Các thì tiếng Anh')).toBeInTheDocument()
    expect(screen.getByText('S + V(s/es) + O')).toBeInTheDocument()
    expect(screen.getByText('Diễn tả thói quen lặp lại.')).toBeInTheDocument()
    expect(screen.getByText('"She reviews new words every morning."')).toBeInTheDocument()
    expect(screen.getByText('(Cô ấy ôn từ mới mỗi buổi sáng.)')).toBeInTheDocument()

    const buttons = within(statusGroup()).getAllByRole('button')
    expect(buttons).toHaveLength(3)
    ;['Chưa học', 'Đang ôn', 'Đã học'].forEach((name, index) => expect(buttons[index]).toHaveAccessibleName(name))
    expect(within(statusGroup()).getByRole('button', { name: 'Chưa học' })).toHaveAttribute('aria-pressed', 'true')

    expect(screen.getByRole('link', { name: 'Quay lại Ngữ pháp tiếng Anh' })).toHaveAttribute('href', '/grammar?tab=tenses')
    expect(screen.getByRole('link', { name: 'Quay lại danh sách' })).toHaveAttribute('href', '/grammar?tab=tenses')
  })

  it('thì hệ thống không có nút Sửa và Xóa', async () => {
    setup()
    renderApp(`/grammar/${presentSimple.id}`)

    await screen.findByRole('heading', { level: 2, name: 'Hiện tại đơn (Present Simple)' })
    expect(screen.queryByRole('link', { name: /^Sửa/ })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Xóa/ })).not.toBeInTheDocument()
  })

  it('cấu trúc cá nhân có Sửa (dẫn tới form sửa) và hiện nguyên văn ví dụ khi không tách được nghĩa', async () => {
    setup()
    renderApp(`/grammar/${conditional.id}`)

    expect(
      await screen.findByRole('heading', { level: 2, name: 'Câu điều kiện loại 2 (Second Conditional)' }),
    ).toBeInTheDocument()
    expect(screen.getByText('Các cấu trúc ngữ pháp')).toBeInTheDocument()
    expect(screen.getByText(/If I were you, I would study harder\.\s+Not parsed/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: `Sửa cấu trúc ${conditional.title}` })).toHaveAttribute(
      'href',
      `/grammar/${conditional.id}/edit`,
    )
    expect(screen.getByRole('button', { name: `Xóa cấu trúc ${conditional.title}` })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Quay lại danh sách' })).toHaveAttribute('href', '/grammar?tab=structures')
  })

  it('đổi trạng thái ở Chi tiết, quay lại danh sách thấy huy hiệu đã đổi', async () => {
    const api = setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar')

    const listCard = () => screen.getByRole('link', { name: 'Quá khứ đơn' }).closest('article')!
    await screen.findByRole('link', { name: 'Quá khứ đơn' })
    expect(within(listCard()).getByText('Chưa học')).toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Quá khứ đơn' }))
    await screen.findByRole('heading', { level: 2, name: 'Quá khứ đơn (Past Simple)' })

    await user.click(within(statusGroup()).getByRole('button', { name: 'Đã học' }))
    expect(within(statusGroup()).getByRole('button', { name: 'Đã học' })).toHaveAttribute('aria-pressed', 'true')
    expect(within(statusGroup()).getByRole('button', { name: 'Chưa học' })).toHaveAttribute('aria-pressed', 'false')
    await waitFor(() => expect(api.store.find((t) => t.id === pastSimple.id)?.status).toBe('LEARNED'))
    expect(api.requests).toEqual([
      { method: 'PUT', path: `/grammar/${pastSimple.id}/progress`, body: { status: 'LEARNED' } },
    ])

    await user.click(screen.getByRole('link', { name: 'Quay lại danh sách' }))
    expect(currentUrl(router)).toBe('/grammar?tab=tenses')
    await waitFor(() => expect(within(listCard()).getByText('Đã học')).toBeInTheDocument())
    expect(within(listCard()).queryByText('Chưa học')).not.toBeInTheDocument()
  })

  it('cập nhật lạc quan: huy hiệu đổi ngay; lưu lỗi thì trả lại trạng thái cũ và báo lỗi', async () => {
    setup()
    server.use(
      http.put('/api/v1/grammar/:id/progress', async () => {
        await delay(50)
        return problem(500, 'INTERNAL_ERROR')
      }),
    )
    const user = userEvent.setup()
    renderApp(`/grammar/${pastSimple.id}`)
    await screen.findByRole('heading', { level: 2, name: 'Quá khứ đơn (Past Simple)' })

    await user.click(within(statusGroup()).getByRole('button', { name: 'Đang ôn' }))
    expect(within(statusGroup()).getByRole('button', { name: 'Đang ôn' })).toHaveAttribute('aria-pressed', 'true')

    expect(await screen.findByRole('alert')).toHaveTextContent('Chưa lưu được trạng thái học.')
    expect(within(statusGroup()).getByRole('button', { name: 'Chưa học' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('xóa cấu trúc cá nhân phải xác nhận, xong về tab cấu trúc và thẻ không còn', async () => {
    const api = setup()
    const user = userEvent.setup()
    const { router } = renderApp(`/grammar/${conditional.id}`)

    const trigger = await screen.findByRole('button', { name: `Xóa cấu trúc ${conditional.title}` })
    await user.click(trigger)
    const dialog = screen.getByRole('dialog', { name: 'Xóa cấu trúc ngữ pháp?' })
    expect(dialog).toHaveTextContent('Không thể hoàn tác.')

    // Hủy thì không gọi API và focus quay về nút Xóa.
    await user.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    expect(api.requests).toEqual([])
    expect(trigger).toHaveFocus()

    await user.click(trigger)
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Xóa cấu trúc' }))
    await waitFor(() => expect(currentUrl(router)).toBe('/grammar?tab=structures'))
    expect(await screen.findByRole('heading', { name: 'Bạn chưa có cấu trúc ngữ pháp nào' })).toBeInTheDocument()
    expect(api.requests).toEqual([{ method: 'DELETE', path: `/grammar/${conditional.id}` }])
  })

  it('không tìm thấy (404) có trạng thái riêng kèm liên kết về danh sách', async () => {
    setup()
    renderApp('/grammar/00000000-0000-4000-a000-0000000000ff')

    expect(await screen.findByRole('heading', { name: 'Không tìm thấy cấu trúc ngữ pháp' })).toBeInTheDocument()
    expect(screen.getByText('Cấu trúc này không tồn tại hoặc đã bị xóa.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Quay lại danh sách' })).toHaveAttribute('href', '/grammar')
    expect(screen.queryByRole('group', { name: 'Cập nhật trạng thái học' })).not.toBeInTheDocument()
  })

  it('lỗi khác 404 hiện thông báo lỗi và Thử lại; đang tải có chữ cho trình đọc màn hình', async () => {
    let fail = true
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/grammar/:id', async () => {
        await delay(20)
        return fail ? problem(500, 'INTERNAL_ERROR') : HttpResponse.json(presentSimple)
      }),
    )
    const user = userEvent.setup()
    renderApp(`/grammar/${presentSimple.id}`)

    expect(await screen.findByText('Đang tải cấu trúc ngữ pháp…')).toBeInTheDocument()
    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra, vui lòng thử lại.')
    fail = false
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('heading', { level: 2, name: 'Hiện tại đơn (Present Simple)' })).toBeInTheDocument()
  })

  it('dùng được bằng bàn phím: Tab tới nút trạng thái, Space để lưu', async () => {
    const api = setup()
    const user = userEvent.setup()
    renderApp(`/grammar/${presentSimple.id}`)
    await screen.findByRole('heading', { level: 2, name: 'Hiện tại đơn (Present Simple)' })

    const notStarted = within(statusGroup()).getByRole('button', { name: 'Chưa học' })
    notStarted.focus()
    await user.tab()
    const reviewing = within(statusGroup()).getByRole('button', { name: 'Đang ôn' })
    expect(reviewing).toHaveFocus()
    await user.keyboard(' ')
    await waitFor(() => expect(api.store.find((t) => t.id === presentSimple.id)?.status).toBe('REVIEWING'))
    expect(reviewing).toHaveAttribute('aria-pressed', 'true')

    await user.tab()
    await user.tab()
    expect(screen.getByRole('link', { name: 'Quay lại danh sách' })).toHaveFocus()
  })
})
