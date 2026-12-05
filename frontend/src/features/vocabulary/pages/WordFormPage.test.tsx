import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'

import { problem, signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers, word } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const travel = category({ name: 'Du lịch' })
const office = category({ name: 'Công sở' })

function setup(words = [word({ categoryId: travel.id, term: 'airport', meaning: 'sân bay', categoryName: 'Du lịch' })]) {
  const api = categoryHandlers([travel, office], words)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

describe('WordCreatePage', () => {
  it('form mở trống, chọn sẵn danh mục theo ?categoryId= và có thẻ xem trước theo thời gian thực', async () => {
    setup()
    renderApp(`/words/new?categoryId=${office.id}`)
    const user = userEvent.setup()

    const category = await screen.findByLabelText('Danh mục lưu trữ')
    expect(category).toHaveValue(office.id)
    expect(screen.getByLabelText('Từ tiếng Anh')).toHaveValue('')
    expect(screen.getByLabelText('Từ tiếng Anh')).toHaveAttribute('placeholder', 'Ví dụ: collaborate')

    await user.type(screen.getByLabelText('Từ tiếng Anh'), 'collaborate')
    await user.click(screen.getByRole('button', { name: 'Động từ' }))
    await user.type(screen.getByLabelText('Nghĩa tiếng Việt'), 'Cộng tác')
    await user.type(screen.getByLabelText('Câu ví dụ (không bắt buộc)'), 'We collaborate.')

    const preview = screen.getByTestId('word-preview')
    expect(preview).toHaveTextContent('collaborateĐộng từCộng tác“We collaborate.”')
    expect(screen.getByRole('button', { name: 'Động từ' })).toHaveAttribute('aria-pressed', 'true')
    // Từ loại không bắt buộc: bấm lại để bỏ chọn.
    await user.click(screen.getByRole('button', { name: 'Động từ' }))
    expect(screen.getByRole('button', { name: 'Động từ' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('Topbar có phụ đề và ô Danh mục dùng mũi tên icon Material thay mũi tên hệ điều hành', async () => {
    setup()
    renderApp('/words/new')

    expect(await screen.findByRole('heading', { level: 1, name: 'Thêm từ mới theo danh mục' })).toBeInTheDocument()
    expect(
      screen.getByText('Lưu từ vựng mới kèm nghĩa tiếng Việt, câu ví dụ và nghĩa câu ví dụ vào đúng chủ đề'),
    ).toBeInTheDocument()
    const select = await screen.findByLabelText('Danh mục lưu trữ')
    expect(select).toHaveClass('appearance-none')
    expect(within(select.parentElement!).getByText('expand_more')).toHaveAttribute('aria-hidden', 'true')
  })

  it('có đủ 6 từ loại, gồm Cụm động từ', async () => {
    setup()
    renderApp('/words/new')

    const group = await screen.findByRole('group', { name: 'Chọn từ loại' })
    expect(within(group).getAllByRole('button').map((b) => b.textContent)).toEqual([
      'Động từ',
      'Danh từ',
      'Tính từ',
      'Trạng từ',
      'Cụm động từ',
      'Cụm từ',
    ])
  })

  it('lưu xong thì gửi đúng dữ liệu, giữ danh mục, xóa các ô và cập nhật Vừa thêm gần đây', async () => {
    const api = setup()
    renderApp(`/words/new?categoryId=${travel.id}`)
    const user = userEvent.setup()

    const recent = await screen.findByRole('article', { name: 'Vừa thêm gần đây' })
    expect(await within(recent).findByText('airport')).toBeInTheDocument()

    await user.type(screen.getByLabelText('Từ tiếng Anh'), '  hotel ')
    await user.click(screen.getByRole('button', { name: 'Danh từ' }))
    await user.type(screen.getByLabelText('Nghĩa tiếng Việt'), 'khách sạn')
    await user.click(screen.getByRole('button', { name: 'Lưu vào danh mục' }))

    expect(await screen.findByText('Đã lưu từ mới vào danh mục!')).toBeInTheDocument()
    expect(api.words[0]).toMatchObject({
      categoryId: travel.id,
      term: 'hotel',
      partOfSpeech: 'NOUN',
      meaning: 'khách sạn',
      example: null,
    })
    expect(screen.getByLabelText('Từ tiếng Anh')).toHaveValue('')
    expect(screen.getByLabelText('Từ tiếng Anh')).toHaveFocus()
    expect(screen.getByLabelText('Danh mục lưu trữ')).toHaveValue(travel.id)
    expect(await within(recent).findByText('hotel')).toBeInTheDocument()
    expect(within(recent).getByText('2 từ')).toBeInTheDocument()
  })

  it('thêm từ trùng thì báo "Từ này đã có trong danh mục" ở ô từ', async () => {
    setup()
    renderApp(`/words/new?categoryId=${travel.id}`)
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Từ tiếng Anh'), 'AIRPORT')
    await user.type(screen.getByLabelText('Nghĩa tiếng Việt'), 'phi trường')
    await user.click(screen.getByRole('button', { name: 'Lưu vào danh mục' }))

    const term = screen.getByLabelText('Từ tiếng Anh')
    await waitFor(() => expect(term).toHaveAccessibleDescription('Từ này đã có trong danh mục.'))
    expect(term).toHaveFocus()
  })

  it('báo lỗi bắt buộc ngay ở ô', async () => {
    setup()
    renderApp('/words/new')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Lưu vào danh mục' }))

    expect(screen.getByLabelText('Từ tiếng Anh')).toHaveAccessibleDescription('Vui lòng nhập từ tiếng Anh.')
    expect(screen.getByLabelText('Nghĩa tiếng Việt')).toHaveAccessibleDescription('Vui lòng nhập nghĩa tiếng Việt.')
  })

  it('vượt 5.000 từ thì báo hạn mức', async () => {
    setup()
    server.use(http.post('/api/v1/words', () => problem(422, 'LIMIT_EXCEEDED')))
    renderApp('/words/new')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Từ tiếng Anh'), 'one')
    await user.type(screen.getByLabelText('Nghĩa tiếng Việt'), 'một')
    await user.click(screen.getByRole('button', { name: 'Lưu vào danh mục' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Bạn đã có 5.000 từ, mức tối đa cho phép.')
  })

  it('chưa có danh mục thì hướng dẫn tạo danh mục trước', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers([]).handlers)
    renderApp('/words/new')

    expect(await screen.findByRole('heading', { name: 'Bạn chưa có danh mục nào' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Tạo danh mục' })).toHaveAttribute('href', '/categories/new')
  })
})

describe('WordEditPage', () => {
  const coffee = word({
    categoryId: travel.id,
    categoryName: 'Du lịch',
    term: 'coffee',
    partOfSpeech: 'NOUN',
    meaning: 'cà phê',
    example: 'A cup of coffee.',
  })

  it('điền sẵn nội dung, lưu được và chuyển danh mục', async () => {
    const api = setup([coffee])
    const { router } = renderApp(`/words/${coffee.id}/edit`)
    const user = userEvent.setup()

    expect(await screen.findByRole('heading', { level: 1, name: 'Sửa từ vựng' })).toBeInTheDocument()
    const term = await screen.findByLabelText('Từ tiếng Anh')
    expect(term).toHaveValue('coffee')
    expect(screen.getByRole('button', { name: 'Danh từ' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByLabelText('Câu ví dụ (không bắt buộc)')).toHaveValue('A cup of coffee.')

    await user.selectOptions(screen.getByLabelText('Danh mục lưu trữ'), office.id)
    await user.clear(screen.getByLabelText('Câu ví dụ (không bắt buộc)'))
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

    await waitFor(() => expect(currentUrl(router)).toBe(`/categories/${office.id}`))
    expect(api.words[0]).toMatchObject({ categoryId: office.id, term: 'coffee', example: null })
  })

  it('xóa phải xác nhận rồi về danh mục', async () => {
    const api = setup([coffee])
    const { router } = renderApp(`/words/${coffee.id}/edit`)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa từ' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa từ này?' })
    await user.click(within(dialog).getByRole('button', { name: 'Xóa từ' }))

    await waitFor(() => expect(currentUrl(router)).toBe(`/categories/${travel.id}`))
    expect(api.words).toHaveLength(0)
  })

  it('từ không tồn tại hoặc của người khác thì báo không tìm thấy', async () => {
    setup()
    renderApp('/words/00000000-0000-0000-0000-000000000000/edit')

    expect(await screen.findByRole('heading', { name: 'Không tìm thấy từ này.' })).toBeInTheDocument()
  })
})
