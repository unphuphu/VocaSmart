import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { ME } from '@/test/authHandlers'
import { categoryHandlers } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

function signedInWith(features: Partial<typeof ME.features>) {
  server.use(
    http.get('/api/v1/auth/me', () => HttpResponse.json({ ...ME, features: { ...ME.features, ...features } })),
  )
}

describe('Sidebar', () => {
  it('có đủ 8 mục (7 mục của dashboard.html và Bài học), logo auto_stories, tên và mục tiêu ngày', async () => {
    signedInWith({})
    renderApp('/')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    for (const label of ['Tổng quan', 'Bài học', 'Danh mục từ mới', 'Kiểm tra & Flashcard', 'Ngữ pháp tiếng Anh']) {
      expect(within(nav).getByRole('link', { name: label })).toBeInTheDocument()
    }
    expect(within(nav).getAllByText('Sắp ra mắt')).toHaveLength(3)
    expect(screen.getByText('Minh Anh')).toBeInTheDocument()
    expect(screen.getByText('Mục tiêu: 25 từ/ngày')).toBeInTheDocument()
    expect(screen.getByText('auto_stories')).toBeInTheDocument()
  })

  it('mục v1.1 khi tắt không phải liên kết, có chữ "Sắp ra mắt" và aria-disabled', async () => {
    signedInWith({ translation: false, chat: false, shadowing: false })
    renderApp('/')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    for (const label of ['Dịch tiếng Anh', 'Shadowing', 'Chat AI']) {
      expect(within(nav).queryByRole('link', { name: new RegExp(label) })).not.toBeInTheDocument()
      const item = within(nav).getByText(label).closest('[aria-disabled="true"]')
      expect(item).toHaveTextContent('Sắp ra mắt')
    }
  })

  it('nền Sidebar kéo dài hết trang dài, phần nội dung dính ở đầu khung nhìn; "Sắp ra mắt" nằm dưới tên mục', async () => {
    signedInWith({ translation: false })
    renderApp('/')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    const aside = nav.closest('aside')!
    expect(aside).toHaveClass('sticky', 'top-0', 'h-screen')
    // Nền và viền đặt ở cột ngoài (co giãn theo chiều cao trang), không ở phần dính cao đúng 100vh.
    expect(aside).not.toHaveClass('bg-surface-container-lowest')
    expect(aside.parentElement).toHaveClass('w-sidebar', 'bg-surface-container-lowest', 'border-r')
    const label = within(nav).getByText('Dịch tiếng Anh')
    expect(label.parentElement).toHaveClass('flex-col')
    expect(label.parentElement).toHaveTextContent('Dịch tiếng AnhSắp ra mắt')
  })

  it('tính năng bật thì mục trở thành liên kết', async () => {
    signedInWith({ chat: true })
    renderApp('/')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    expect(within(nav).getByRole('link', { name: 'Chat AI' })).toHaveAttribute('href', '/chat')
    expect(within(nav).getAllByText('Sắp ra mắt')).toHaveLength(2)
  })

  it('điều hướng bằng bàn phím và đánh dấu trang hiện tại', async () => {
    signedInWith({})
    server.use(...categoryHandlers().handlers)
    const { router } = renderApp('/')
    const user = userEvent.setup()

    const link = await screen.findByRole('link', { name: 'Danh mục từ mới' })
    link.focus()
    await user.keyboard('{Enter}')

    expect(currentUrl(router)).toBe('/categories')
    expect(screen.getByRole('link', { name: 'Danh mục từ mới' })).toHaveAttribute('aria-current', 'page')
    expect(screen.getByRole('heading', { level: 1, name: 'Quản lý danh mục từ mới' })).toBeInTheDocument()
  })

  it('vào thẳng route v1.1 đang tắt thì thấy "Sắp ra mắt" thay cho màn hình', async () => {
    signedInWith({ translation: false })
    renderApp('/translate')

    expect(await screen.findByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 2, name: 'Sắp ra mắt' })).toBeInTheDocument()
  })
})
