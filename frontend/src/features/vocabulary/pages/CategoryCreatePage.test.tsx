import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'

import { problem, signedInHandlers } from '@/test/authHandlers'
import { categoryHandlers } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('CategoryCreatePage', () => {
  it('thẻ xem trước cập nhật theo nội dung đang gõ', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers().handlers)
    renderApp('/categories/new')
    const user = userEvent.setup()

    const preview = await screen.findByTestId('category-preview')
    expect(preview).toHaveTextContent('Tên danh mục0 từ')
    await user.type(screen.getByLabelText('Tên danh mục'), 'Tiếng Anh du lịch')
    await user.type(screen.getByLabelText('Mô tả ngắn (không bắt buộc)'), 'Sân bay, khách sạn')
    expect(preview).toHaveTextContent('Tiếng Anh du lịch0 từSân bay, khách sạn')
  })

  it('Topbar có phụ đề theo category-create.html', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers().handlers)
    renderApp('/categories/new')

    expect(await screen.findByRole('heading', { level: 1, name: 'Tạo danh mục mới' })).toBeInTheDocument()
    expect(screen.getByText('Tạo chủ đề từ vựng mới để lưu trữ và lên lịch ôn tập')).toBeInTheDocument()
  })

  it('ô tên không nhận ký tự thứ 61, có bộ đếm n/60 và thẻ xem trước tự xuống dòng', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers().handlers)
    renderApp('/categories/new')
    const user = userEvent.setup()

    const name = await screen.findByLabelText('Tên danh mục')
    expect(name).toHaveAttribute('maxLength', '60')
    expect(screen.getByText('0/60')).toBeInTheDocument()
    await user.type(name, 'x'.repeat(61))
    expect(name).toHaveValue('x'.repeat(60))
    expect(screen.getByText('60/60')).toBeInTheDocument()
    expect(screen.getByText('x'.repeat(60))).toHaveClass('break-words')
  })

  it('báo lỗi ngay ở ô và focus ô lỗi đầu tiên', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers().handlers)
    renderApp('/categories/new')
    const user = userEvent.setup()

    await user.click(await screen.findByLabelText('Mô tả ngắn (không bắt buộc)'))
    await user.paste('x'.repeat(201))
    await user.click(screen.getByRole('button', { name: 'Tạo danh mục' }))

    const name = screen.getByLabelText('Tên danh mục')
    expect(name).toHaveAccessibleDescription('Vui lòng nhập tên danh mục. 0/60')
    expect(name).toHaveFocus()
    expect(screen.getByLabelText('Mô tả ngắn (không bắt buộc)')).toHaveAccessibleDescription(
      'Mô tả tối đa 200 ký tự.',
    )
  })

  it('tạo xong thì gửi đúng dữ liệu, báo thành công và chuyển tới danh mục mới', async () => {
    const api = categoryHandlers()
    server.use(...signedInHandlers(), ...api.handlers)
    const { router } = renderApp('/categories/new')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên danh mục'), '  Du lịch  ')
    await user.click(screen.getByRole('button', { name: 'Tạo danh mục' }))

    await waitFor(() => expect(api.store).toHaveLength(1))
    expect(api.store[0]).toMatchObject({ name: 'Du lịch', description: null })
    await waitFor(() => expect(currentUrl(router)).toBe(`/categories/${api.store[0]!.id}`))
    expect(await screen.findByRole('heading', { level: 2, name: 'Du lịch' })).toBeInTheDocument()
    expect(screen.getByText('Đã tạo danh mục mới thành công!')).toBeInTheDocument()
  })

  it('đã có 100 danh mục thì báo vượt hạn mức', async () => {
    server.use(
      ...signedInHandlers(),
      http.post('/api/v1/categories', () => problem(422, 'LIMIT_EXCEEDED')),
    )
    renderApp('/categories/new')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên danh mục'), 'Thứ 101')
    await user.click(screen.getByRole('button', { name: 'Tạo danh mục' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Bạn đã có 100 danh mục, mức tối đa cho phép.')
  })

  it('nút quay lại và Hủy về danh sách danh mục', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers().handlers)
    const { router } = renderApp('/categories/new')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('link', { name: 'Hủy' }))
    expect(currentUrl(router)).toBe('/categories')
  })
})
