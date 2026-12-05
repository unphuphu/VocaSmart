import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import type { GrammarTopic } from '@/features/grammar/api'
import { problem, signedInHandlers } from '@/test/authHandlers'
import { grammarHandlers, structure, tense } from '@/test/grammarHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const presentSimple = tense(1, { titleVi: 'Hiện tại đơn', titleEn: 'Present Simple' })
const passive = structure({
  title: 'Câu bị động (Passive Voice)',
  titleVi: 'Câu bị động',
  titleEn: 'Passive Voice',
  formula: 'S + be + V3/ed',
  description: 'Nhấn mạnh hành động.',
  example: 'The report was written yesterday.\n(Báo cáo được viết hôm qua.)',
  exampleEn: 'The report was written yesterday.',
  exampleVi: 'Báo cáo được viết hôm qua.',
  status: 'REVIEWING',
})

function setup(initial: GrammarTopic[] = [presentSimple]) {
  const api = grammarHandlers(initial)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

const field = (name: string) => screen.getByLabelText(name)
const statusGroup = () => screen.getByRole('group', { name: 'Trạng thái học' })
const preview = () => screen.getByTestId('grammar-preview')
const submit = () => screen.getByRole('button', { name: 'Lưu cấu trúc ngữ pháp' })

describe('GrammarFormPage: thêm mới', () => {
  it('mở trống, chỉ có placeholder, không có ô Phân loại; xem trước và bộ đếm cập nhật khi gõ', async () => {
    setup()
    const user = userEvent.setup()
    renderApp('/grammar/new')

    expect(await screen.findByRole('heading', { level: 1, name: 'Thêm cấu trúc ngữ pháp' })).toBeInTheDocument()
    for (const name of ['Tiêu đề', 'Công thức', 'Mô tả', 'Ví dụ']) {
      expect(field(name)).toHaveValue('')
    }
    expect(field('Tiêu đề')).toHaveAttribute('placeholder', 'Ví dụ: Câu điều kiện loại 2 (Second Conditional)')
    expect(screen.queryByLabelText('Phân loại')).not.toBeInTheDocument()
    expect(within(statusGroup()).getByRole('button', { name: 'Chưa học' })).toHaveAttribute('aria-pressed', 'true')
    expect(preview()).toHaveTextContent('Tiêu đề cấu trúc ngữ pháp')

    // maxLength chặn ký tự thừa; bộ đếm gắn vào ô qua aria-describedby.
    expect(field('Tiêu đề')).toHaveAttribute('maxLength', '120')
    expect(field('Công thức')).toHaveAttribute('maxLength', '200')
    // Mô tả và ví dụ không giới hạn: không có maxLength, bộ đếm chỉ đếm ký tự.
    expect(field('Mô tả')).not.toHaveAttribute('maxLength')
    expect(field('Ví dụ')).not.toHaveAttribute('maxLength')
    expect(field('Mô tả')).toHaveAccessibleDescription('0 ký tự')

    await user.type(field('Tiêu đề'), 'Câu điều kiện loại 2 (Second Conditional)')
    await user.type(field('Công thức'), 'If + S + V2/ed, S + would + V-inf')
    await user.type(field('Ví dụ'), 'If I were you, I would study harder.{Enter}(Nếu tôi là bạn, tôi sẽ học chăm hơn.)')
    await user.click(within(statusGroup()).getByRole('button', { name: 'Đã học' }))

    expect(within(preview()).getByRole('heading', { name: 'Câu điều kiện loại 2 (Second Conditional)' })).toBeInTheDocument()
    expect(preview()).toHaveTextContent('If + S + V2/ed, S + would + V-inf')
    expect(preview()).toHaveTextContent('Mô tả cách dùng của cấu trúc ngữ pháp.')
    // Xuống dòng giữa câu tiếng Anh và nghĩa được giữ (whitespace-pre-line).
    expect(within(preview()).getByText(/If I were you, I would study harder\.\s+\(Nếu tôi là bạn/).textContent).toBe(
      'If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)',
    )
    expect(screen.getByRole('complementary', { name: 'Xem trước thẻ ngữ pháp' })).toHaveTextContent('Đã học')
    expect(field('Tiêu đề')).toHaveAccessibleDescription(expect.stringContaining('41/120'))
  })

  it('thiếu trường: báo lỗi, focus ô đầu tiên còn trống và không gọi API', async () => {
    const api = setup()
    const user = userEvent.setup()
    renderApp('/grammar/new')

    await user.type(await screen.findByLabelText('Tiêu đề'), 'Câu bị động')
    await user.type(field('Mô tả'), '   ')
    await user.click(submit())

    expect(await screen.findByText('Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ.')).toBeInTheDocument()
    expect(field('Công thức')).toHaveAttribute('aria-invalid', 'true')
    expect(field('Công thức')).toHaveAccessibleDescription(expect.stringContaining('Vui lòng nhập công thức.'))
    expect(field('Mô tả')).toHaveAttribute('aria-invalid', 'true')
    expect(field('Ví dụ')).toHaveAttribute('aria-invalid', 'true')
    expect(field('Tiêu đề')).not.toHaveAttribute('aria-invalid')
    expect(field('Công thức')).toHaveFocus()
    expect(api.requests).toEqual([])
  })

  it('lưu xong: toast, về tab cấu trúc và thẻ mới hiện ngay', async () => {
    const api = setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar?tab=structures')

    // Mở danh sách trước để cache tab cấu trúc đã có (trống): thẻ mới phải hiện nhờ invalidate, không phải lần tải đầu.
    expect(await screen.findByRole('heading', { name: 'Bạn chưa có cấu trúc ngữ pháp nào' })).toBeInTheDocument()
    await user.click(screen.getAllByRole('link', { name: 'Thêm cấu trúc ngữ pháp' })[0]!)
    expect(currentUrl(router)).toBe('/grammar/new')

    await user.type(await screen.findByLabelText('Tiêu đề'), '  Câu điều kiện loại 2 (Second Conditional) ')
    await user.type(field('Công thức'), 'If + S + V2/ed, S + would + V-inf')
    await user.type(field('Mô tả'), 'Giả định trái với hiện tại.')
    await user.type(field('Ví dụ'), 'If I were you, I would study harder.{Enter}(Nếu tôi là bạn, tôi sẽ học chăm hơn.)')
    await user.click(within(statusGroup()).getByRole('button', { name: 'Đang ôn' }))
    await user.click(submit())

    await waitFor(() => expect(currentUrl(router)).toBe('/grammar?tab=structures'))
    expect(await screen.findByText('Đã lưu cấu trúc ngữ pháp!')).toBeInTheDocument()
    const card = (await screen.findByRole('link', { name: 'Câu điều kiện loại 2' })).closest('article')!
    expect(within(card).getByText('Second Conditional')).toBeInTheDocument()
    expect(within(card).getByText('Đang ôn')).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Các cấu trúc ngữ pháp (1)' })).toHaveAttribute('aria-selected', 'true')
    expect(api.requests).toEqual([
      {
        method: 'POST',
        path: '/grammar',
        body: {
          title: 'Câu điều kiện loại 2 (Second Conditional)',
          formula: 'If + S + V2/ed, S + would + V-inf',
          description: 'Giả định trái với hiện tại.',
          example: 'If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)',
          details: '',
          status: 'REVIEWING',
        },
      },
    ])

    // Toast có nút đóng dùng được bằng bàn phím.
    await user.click(screen.getByRole('button', { name: 'Đóng thông báo' }))
    expect(screen.queryByText('Đã lưu cấu trúc ngữ pháp!')).not.toBeInTheDocument()
  })

  it('lỗi server (vượt 200 cấu trúc) hiện trên form, giữ nguyên dữ liệu đã nhập', async () => {
    setup()
    server.use(http.post('/api/v1/grammar', () => HttpResponse.json(
      { type: 'about:blank', status: 422, title: 'LIMIT_EXCEEDED', code: 'LIMIT_EXCEEDED', limit: 200 },
      { status: 422 },
    )))
    const user = userEvent.setup()
    const { router } = renderApp('/grammar/new')

    await user.type(await screen.findByLabelText('Tiêu đề'), 'Câu bị động')
    await user.type(field('Công thức'), 'S + be + V3')
    await user.type(field('Mô tả'), 'Nhấn mạnh hành động.')
    await user.type(field('Ví dụ'), 'It was done.')
    await user.click(submit())

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Bạn đã có 200 cấu trúc ngữ pháp, mức tối đa cho phép. Hãy xóa bớt cấu trúc cũ.',
    )
    expect(currentUrl(router)).toBe('/grammar/new')
    expect(field('Tiêu đề')).toHaveValue('Câu bị động')
    expect(screen.queryByText('Đã lưu cấu trúc ngữ pháp!')).not.toBeInTheDocument()
  })

  it('lỗi kiểm tra dữ liệu của backend được gắn vào đúng ô', async () => {
    setup()
    server.use(http.post('/api/v1/grammar', () => problem(400, 'VALIDATION_ERROR', { formula: 'Size' })))
    const user = userEvent.setup()
    renderApp('/grammar/new')

    await user.type(await screen.findByLabelText('Tiêu đề'), 'Câu bị động')
    await user.type(field('Công thức'), 'S + be + V3')
    await user.type(field('Mô tả'), 'Nhấn mạnh hành động.')
    await user.type(field('Ví dụ'), 'It was done.')
    await user.click(submit())

    await waitFor(() => expect(field('Công thức')).toHaveAttribute('aria-invalid', 'true'))
    expect(field('Công thức')).toHaveAccessibleDescription(expect.stringContaining('Công thức tối đa 200 ký tự.'))
    expect(field('Công thức')).toHaveFocus()
  })

  it('soạn bài học chi tiết bằng thanh chèn ký hiệu, xem trước ngay và gửi kèm khi lưu', async () => {
    const api = setup()
    const user = userEvent.setup()
    renderApp('/grammar/new')

    const lesson = await screen.findByLabelText('Nội dung bài học')
    expect(screen.getByRole('heading', { level: 3, name: 'Bài học chi tiết' })).toBeInTheDocument()
    expect(screen.getByText('Không bắt buộc')).toBeInTheDocument()
    expect(lesson).not.toHaveAttribute('maxLength')
    expect(screen.getByTestId('grammar-lesson-preview')).toHaveTextContent('Bài học sẽ hiện ở đây khi bạn bắt đầu soạn.')

    const tools = screen.getByRole('group', { name: 'Chèn định dạng bài học' })
    await user.click(within(tools).getByRole('button', { name: 'Tiêu đề mục' }))
    await waitFor(() => expect(lesson).toHaveFocus())
    await user.keyboard('Cách dùng')
    await user.click(within(tools).getByRole('button', { name: 'Công thức' }))
    await waitFor(() => expect(lesson).toHaveFocus())
    await user.keyboard('S + be + V3')
    await user.click(within(tools).getByRole('button', { name: 'Ví dụ kèm nghĩa' }))
    await waitFor(() => expect(lesson).toHaveFocus())
    await user.keyboard('It was done.{ArrowDown}{End}Nó đã được làm.')
    expect(lesson).toHaveValue('## Cách dùng\n| S + be + V3\n> It was done.\n= Nó đã được làm.')
    expect(lesson).toHaveAccessibleDescription(expect.stringContaining('ký tự'))

    const lessonPreview = screen.getByTestId('grammar-lesson-preview')
    expect(within(lessonPreview).getByRole('heading', { level: 4, name: 'Cách dùng' })).toBeInTheDocument()
    expect(within(lessonPreview).getByText('S + be + V3')).toBeInTheDocument()
    expect(within(lessonPreview).getByText('It was done.')).toHaveAttribute('lang', 'en')
    expect(within(lessonPreview).getByText('Nó đã được làm.')).toBeInTheDocument()

    await user.type(field('Tiêu đề'), 'Câu bị động')
    await user.type(field('Công thức'), 'S + be + V3')
    await user.type(field('Mô tả'), 'Nhấn mạnh hành động.')
    await user.type(field('Ví dụ'), 'It was done.')
    await user.click(submit())

    await waitFor(() => expect(api.requests).toHaveLength(1))
    expect(api.requests[0]!.body).toMatchObject({
      details: '## Cách dùng\n| S + be + V3\n> It was done.\n= Nó đã được làm.',
    })
  })

  it('nút Hủy và nút quay lại về tab cấu trúc', async () => {
    setup()
    renderApp('/grammar/new')

    expect(await screen.findByRole('link', { name: 'Hủy' })).toHaveAttribute('href', '/grammar?tab=structures')
    expect(screen.getByRole('link', { name: 'Quay lại Ngữ pháp tiếng Anh' })).toHaveAttribute(
      'href',
      '/grammar?tab=structures',
    )
  })

  it('dùng được bằng bàn phím: Tab qua các ô, chọn trạng thái bằng Space, Enter để lưu', async () => {
    const api = setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar/new')

    const title = await screen.findByLabelText('Tiêu đề')
    title.focus()
    await user.keyboard('Câu bị động')
    await user.tab()
    expect(field('Công thức')).toHaveFocus()
    await user.keyboard('S + be + V3')
    await user.tab()
    await user.keyboard('Nhấn mạnh hành động.')
    await user.tab()
    await user.keyboard('It was done.')
    await user.tab()
    expect(within(statusGroup()).getByRole('button', { name: 'Chưa học' })).toHaveFocus()
    await user.tab()
    await user.keyboard(' ')
    expect(within(statusGroup()).getByRole('button', { name: 'Đang ôn' })).toHaveAttribute('aria-pressed', 'true')
    title.focus()
    await user.keyboard('{Enter}')

    await waitFor(() => expect(currentUrl(router)).toBe('/grammar?tab=structures'))
    expect(api.requests).toHaveLength(1)
  })
})

describe('GrammarFormPage: sửa', () => {
  it('điền lại dữ liệu cũ (tiêu đề nguyên văn), sửa một ô thì các ô khác và trạng thái giữ nguyên', async () => {
    const api = setup([presentSimple, passive])
    const user = userEvent.setup()
    const { router } = renderApp(`/grammar/${passive.id}/edit`)

    expect(await screen.findByDisplayValue('Câu bị động (Passive Voice)')).toBe(field('Tiêu đề'))
    expect(screen.getByRole('heading', { level: 1, name: 'Sửa cấu trúc ngữ pháp' })).toBeInTheDocument()
    expect(field('Công thức')).toHaveValue('S + be + V3/ed')
    expect(field('Mô tả')).toHaveValue('Nhấn mạnh hành động.')
    expect(field('Ví dụ')).toHaveValue('The report was written yesterday.\n(Báo cáo được viết hôm qua.)')
    expect(within(statusGroup()).getByRole('button', { name: 'Đang ôn' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('link', { name: 'Hủy' })).toHaveAttribute('href', `/grammar/${passive.id}`)

    await user.clear(field('Mô tả'))
    await user.type(field('Mô tả'), 'Nhấn mạnh đối tượng chịu tác động.')
    await user.click(submit())

    await waitFor(() => expect(currentUrl(router)).toBe('/grammar?tab=structures'))
    expect(await screen.findByText('Đã lưu cấu trúc ngữ pháp!')).toBeInTheDocument()
    expect(api.requests).toEqual([
      {
        method: 'PUT',
        path: `/grammar/${passive.id}`,
        body: {
          title: 'Câu bị động (Passive Voice)',
          formula: 'S + be + V3/ed',
          description: 'Nhấn mạnh đối tượng chịu tác động.',
          example: 'The report was written yesterday.\n(Báo cáo được viết hôm qua.)',
          details: '',
          status: 'REVIEWING',
        },
      },
    ])
    const card = (await screen.findByRole('link', { name: 'Câu bị động' })).closest('article')!
    await waitFor(() => expect(card).toHaveTextContent('Nhấn mạnh đối tượng chịu tác động.'))
  })

  it('điền lại bài học chi tiết đã lưu và xem trước được ngay', async () => {
    const withLesson = { ...passive, details: '## Cấu trúc\n| S + be + V3/ed' }
    setup([presentSimple, withLesson])
    renderApp(`/grammar/${withLesson.id}/edit`)

    expect(await screen.findByLabelText('Nội dung bài học')).toHaveValue('## Cấu trúc\n| S + be + V3/ed')
    const lessonPreview = screen.getByTestId('grammar-lesson-preview')
    expect(within(lessonPreview).getByRole('heading', { level: 4, name: 'Cấu trúc' })).toBeInTheDocument()
  })

  it('đang tải có chữ cho trình đọc màn hình; không tìm thấy (404) có trạng thái riêng', async () => {
    setup()
    server.use(
      http.get('/api/v1/grammar/:id', async () => {
        await delay(20)
        return problem(404, 'NOT_FOUND')
      }),
    )
    renderApp('/grammar/00000000-0000-4000-a000-0000000000ff/edit')

    expect(await screen.findByText('Đang tải cấu trúc ngữ pháp…')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Không tìm thấy cấu trúc ngữ pháp' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Tiêu đề')).not.toBeInTheDocument()
  })

  it('lỗi tải khác 404 có Thử lại', async () => {
    let fail = true
    setup([passive])
    server.use(
      http.get('/api/v1/grammar/:id', () => (fail ? problem(500, 'INTERNAL_ERROR') : HttpResponse.json(passive))),
    )
    const user = userEvent.setup()
    renderApp(`/grammar/${passive.id}/edit`)

    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra, vui lòng thử lại.')
    fail = false
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByDisplayValue('Câu bị động (Passive Voice)')).toBeInTheDocument()
  })

  it('thì hệ thống không vào được form sửa', async () => {
    const api = setup()
    renderApp(`/grammar/${presentSimple.id}/edit`)

    expect(await screen.findByRole('heading', { name: 'Không sửa được thì có sẵn' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Tiêu đề')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Chi tiết cấu trúc ngữ pháp' })).toHaveAttribute(
      'href',
      `/grammar/${presentSimple.id}`,
    )
    expect(api.requests).toEqual([])
  })
})
