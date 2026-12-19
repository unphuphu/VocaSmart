import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { problem, signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const travel = category({
  name: 'Du lịch',
  description: 'Sân bay và khách sạn',
  wordCount: 12,
  dueCount: 3,
  masteredCount: 4,
  masteredPercent: 33,
})
const office = category({
  name: 'Công sở',
  wordCount: 5,
  masteredCount: 5,
  masteredPercent: 100,
  mastered: true,
  completedToday: true,
})

function setup(initial = [travel, office]) {
  const api = categoryHandlers(initial)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

describe('CategoriesPage', () => {
  it('hiện danh sách với số liệu thật, chip đếm số danh mục và chọn danh mục đầu tiên', async () => {
    setup()
    renderApp('/categories')

    const list = await screen.findByRole('list')
    const items = within(list).getAllByRole('link')
    expect(items).toHaveLength(2)
    expect(items[0]).toHaveTextContent('Du lịch12 từ3 từ cần ôn hôm nay33% thuộc')
    expect(items[0]).toHaveAttribute('aria-current', 'page')
    expect(items[1]).toHaveTextContent('Đã hoàn thành hôm nay100% thuộc')

    expect(screen.getByRole('button', { name: 'Tất cả (2)' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: 'Cần ôn hôm nay (1)' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Đã thuộc (1)' })).toBeInTheDocument()

    expect(await screen.findByRole('heading', { level: 2, name: 'Du lịch' })).toBeInTheDocument()
    expect(screen.getByText('12 từ vựng • 3 từ cần ôn tập hôm nay')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Ôn danh mục này' })).toHaveAttribute(
      'href',
      `/review?mode=category&categoryId=${travel.id}`,
    )
  })

  it('lọc theo chip và chọn danh mục khác bằng liên kết', async () => {
    setup()
    const { router } = renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Đã thuộc (1)' }))
    await waitFor(() => expect(within(screen.getByRole('list')).getAllByRole('link')).toHaveLength(1))
    await user.click(within(screen.getByRole('list')).getByRole('link'))

    expect(currentUrl(router)).toBe(`/categories/${office.id}`)
    expect(await screen.findByText('5 từ vựng • Đã hoàn thành hôm nay')).toBeInTheDocument()
  })

  it('danh sách rỗng hướng dẫn tạo danh mục đầu tiên', async () => {
    setup([])
    const { router } = renderApp('/categories')
    const user = userEvent.setup()

    expect(await screen.findByRole('heading', { name: 'Chưa có danh mục nào' })).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Tạo danh mục đầu tiên' }))
    expect(currentUrl(router)).toBe('/categories/new')
  })

  it('tạo bằng hộp thoại thì danh sách cập nhật ngay và chọn danh mục mới', async () => {
    const api = setup()
    const { router } = renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Tạo danh mục mới' }))
    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    await user.type(within(dialog).getByLabelText('Tên danh mục'), 'IELTS')
    await user.click(within(dialog).getByRole('button', { name: 'Tạo danh mục' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(currentUrl(router)).toBe(`/categories/${api.store[0]!.id}`)
    expect(await screen.findByRole('button', { name: 'Tất cả (3)' })).toBeInTheDocument()
    expect(await screen.findByRole('heading', { level: 2, name: 'IELTS' })).toBeInTheDocument()
  })

  it('hộp thoại tạo cùng giao diện với hộp thoại sửa: có tên và mô tả, gửi cả mô tả', async () => {
    const api = setup()
    renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Tạo danh mục mới' }))
    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    await user.type(within(dialog).getByLabelText('Tên danh mục'), 'IELTS')
    await user.type(within(dialog).getByLabelText('Mô tả ngắn (không bắt buộc)'), 'Từ vựng thi IELTS')
    await user.click(within(dialog).getByRole('button', { name: 'Tạo danh mục' }))

    await waitFor(() => expect(api.store[0]).toMatchObject({ name: 'IELTS', description: 'Từ vựng thi IELTS' }))
    expect(await screen.findByText('Đã tạo danh mục mới thành công!')).toBeInTheDocument()
  })

  it('/categories/new mở hộp thoại tạo danh mục; Hủy về /categories', async () => {
    setup()
    const { router } = renderApp('/categories/new')
    const user = userEvent.setup()

    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    expect(within(dialog).getByLabelText('Tên danh mục')).toBeInTheDocument()
    expect(within(dialog).getByLabelText('Mô tả ngắn (không bắt buộc)')).toBeInTheDocument()
    await user.click(within(dialog).getByRole('button', { name: 'Hủy' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(currentUrl(router)).toBe('/categories')
  })

  it('/categories/new tạo xong thì chuyển tới danh mục mới', async () => {
    const api = setup([])
    const { router } = renderApp('/categories/new')
    const user = userEvent.setup()

    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    await user.type(within(dialog).getByLabelText('Tên danh mục'), '  Du lịch  ')
    await user.click(within(dialog).getByRole('button', { name: 'Tạo danh mục' }))

    await waitFor(() => expect(api.store).toHaveLength(1))
    expect(api.store[0]).toMatchObject({ name: 'Du lịch', description: null })
    await waitFor(() => expect(currentUrl(router)).toBe(`/categories/${api.store[0]!.id}`))
    // Hộp thoại đóng ở lượt render sau khi đổi URL; kiểm ngay sau khi URL đổi có lúc còn thấy hộp thoại trên CI.
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(await screen.findByRole('heading', { level: 2, name: 'Du lịch' })).toBeInTheDocument()
  })

  it('đã có 300 danh mục thì hộp thoại tạo báo vượt hạn mức', async () => {
    setup()
    server.use(http.post('/api/v1/categories', () => problem(422, 'LIMIT_EXCEEDED')))
    renderApp('/categories/new')
    const user = userEvent.setup()

    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    await user.type(within(dialog).getByLabelText('Tên danh mục'), 'Thứ 301')
    await user.click(within(dialog).getByRole('button', { name: 'Tạo danh mục' }))

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('Bạn đã có 300 danh mục, mức tối đa cho phép.')
  })

  it('nút Thêm từ mới ở Topbar mở trang Thêm từ mới với danh mục đang xem', async () => {
    setup()
    const { router } = renderApp(`/categories/${office.id}`)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('link', { name: 'Thêm từ mới' }))
    expect(currentUrl(router)).toBe(`/words/new?categoryId=${office.id}`)
    expect(await screen.findByRole('heading', { level: 1, name: 'Thêm từ mới theo danh mục' })).toBeInTheDocument()
    expect(await screen.findByLabelText('Danh mục lưu trữ')).toHaveValue(office.id)
  })

  it('ô tên trong hộp thoại không nhận ký tự thứ 61 và có bộ đếm n/60', async () => {
    setup()
    renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Tạo danh mục mới' }))
    const dialog = await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    const name = within(dialog).getByLabelText('Tên danh mục')
    expect(name).toHaveAttribute('maxLength', '60')
    expect(within(dialog).getByText('0/60')).toBeInTheDocument()

    await user.type(name, 'IELTS')
    expect(within(dialog).getByText('5/60')).toBeInTheDocument()
    await user.clear(name)
    await user.type(name, 'a'.repeat(61))
    expect(name).toHaveValue('a'.repeat(60))
    expect(within(dialog).getByText('60/60')).toBeInTheDocument()
  })

  it('tạo trùng tên thì báo ngay ở ô tên', async () => {
    setup()
    renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Tạo danh mục mới' }))
    const dialog = await screen.findByRole('dialog')
    await user.type(within(dialog).getByLabelText('Tên danh mục'), 'du lịch')
    await user.click(within(dialog).getByRole('button', { name: 'Tạo danh mục' }))

    const name = within(dialog).getByLabelText('Tên danh mục')
    await waitFor(() => expect(name).toHaveAccessibleDescription('Bạn đã có danh mục trùng tên. 7/60'))
    expect(name).toHaveFocus()
  })

  it('sửa tên và mô tả trong hộp thoại, danh sách cập nhật ngay', async () => {
    setup()
    renderApp(`/categories/${travel.id}`)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Sửa danh mục Du lịch' }))
    const dialog = await screen.findByRole('dialog', { name: 'Sửa danh mục' })
    const name = within(dialog).getByLabelText('Tên danh mục')
    expect(name).toHaveValue('Du lịch')
    expect(within(dialog).getByLabelText('Mô tả ngắn (không bắt buộc)')).toHaveValue('Sân bay và khách sạn')
    await user.clear(name)
    await user.type(name, 'Du lịch châu Âu')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu thay đổi' }))

    expect(await screen.findByRole('heading', { level: 2, name: 'Du lịch châu Âu' })).toBeInTheDocument()
    expect(within(screen.getByRole('list')).getAllByRole('link')[0]).toHaveTextContent('Du lịch châu Âu')
  })

  it('đóng hộp thoại sửa bằng Esc trả focus về nút đã mở (kiến trúc 9.4)', async () => {
    setup()
    renderApp(`/categories/${travel.id}`)
    const user = userEvent.setup()

    const edit = await screen.findByRole('button', { name: 'Sửa danh mục Du lịch' })
    edit.focus()
    await user.keyboard('{Enter}')
    const dialog = await screen.findByRole('dialog', { name: 'Sửa danh mục' })
    await waitFor(() => expect(dialog).toContainElement(document.activeElement as HTMLElement))
    await user.keyboard('{Escape}')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(edit).toHaveFocus()
  })

  it('đóng hộp thoại tạo bằng Esc trả focus về nút Tạo danh mục mới', async () => {
    setup()
    renderApp('/categories')
    const user = userEvent.setup()

    const create = await screen.findByRole('button', { name: 'Tạo danh mục mới' })
    create.focus()
    await user.keyboard('{Enter}')
    await screen.findByRole('dialog', { name: 'Tạo danh mục mới' })
    await user.keyboard('{Escape}')

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(create).toHaveFocus()
  })

  it('xóa phải xác nhận, nói rõ số từ sẽ mất, rồi bỏ khỏi danh sách', async () => {
    const api = setup()
    const { router } = renderApp(`/categories/${travel.id}`)
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa danh mục Du lịch' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa danh mục?' })
    expect(dialog).toHaveTextContent('Danh mục "Du lịch" có 12 từ, xóa sẽ mất cả 12 từ.')
    await user.click(within(dialog).getByRole('button', { name: 'Xóa danh mục' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/categories'))
    expect(api.store).toHaveLength(1)
    await waitFor(() => expect(within(screen.getByRole('list')).getAllByRole('link')).toHaveLength(1))
    expect(await screen.findByRole('heading', { level: 2, name: 'Công sở' })).toBeInTheDocument()
  })

  it('danh mục không tồn tại hoặc của người khác thì báo không tìm thấy', async () => {
    setup()
    renderApp('/categories/00000000-0000-0000-0000-000000000000')

    expect(await screen.findByRole('heading', { name: 'Không tìm thấy danh mục này.' })).toBeInTheDocument()
  })

  it('lỗi tải danh sách thì cho thử lại', async () => {
    let calls = 0
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/categories', () => {
        calls += 1
        return calls === 1
          ? problem(500, 'INTERNAL')
          : HttpResponse.json({ items: [], counts: { all: 0, dueToday: 0, mastered: 0 } })
      }),
    )
    renderApp('/categories')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('heading', { name: 'Chưa có danh mục nào' })).toBeInTheDocument()
  })
})
