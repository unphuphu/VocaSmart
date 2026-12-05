import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { guestHandlers, ME, problem } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('LoginPage', () => {
  it('báo thiếu trường, gắn lỗi bằng aria-describedby và focus ô lỗi đầu tiên', async () => {
    server.use(...guestHandlers())
    renderApp('/login')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Đăng nhập' }))

    const username = screen.getByLabelText('Tên đăng nhập')
    expect(username).toHaveAttribute('aria-invalid', 'true')
    expect(username).toHaveAccessibleDescription('Vui lòng nhập tên đăng nhập.')
    expect(screen.getByLabelText('Mật khẩu')).toHaveAccessibleDescription('Vui lòng nhập mật khẩu.')
    expect(username).toHaveFocus()
  })

  it('sai đăng nhập chỉ báo lỗi chung', async () => {
    server.use(
      ...guestHandlers(),
      http.post('/api/v1/auth/login', () => problem(401, 'INVALID_CREDENTIALS')),
    )
    renderApp('/login')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên đăng nhập'), 'minhanh')
    await user.type(screen.getByLabelText('Mật khẩu'), 'sai-mat-khau')
    await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Tên đăng nhập hoặc mật khẩu không đúng.')
  })

  it('bị khóa tạm thì báo số phút còn phải chờ theo Retry-After', async () => {
    server.use(
      ...guestHandlers(),
      http.post('/api/v1/auth/login', () =>
        HttpResponse.json(
          { status: 429, code: 'TOO_MANY_ATTEMPTS' },
          { status: 429, headers: { 'Retry-After': '540' } },
        ),
      ),
    )
    renderApp('/login')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên đăng nhập'), 'minhanh')
    await user.type(screen.getByLabelText('Mật khẩu'), 'matkhau123')
    await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 9 phút.',
    )
  })

  it('đăng nhập đúng thì gửi tên đã cắt khoảng trắng và về trang `next`', async () => {
    let body: unknown
    server.use(
      ...guestHandlers(),
      http.post('/api/v1/auth/login', async ({ request }) => {
        body = await request.json()
        return HttpResponse.json(ME)
      }),
    )
    const { router } = renderApp('/login?next=%2Fcategories%3Ftab%3Dall')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên đăng nhập'), '  minhanh ')
    await user.type(screen.getByLabelText('Mật khẩu'), 'matkhau123{Enter}')

    await waitFor(() => expect(currentUrl(router)).toBe('/categories?tab=all'))
    expect(body).toEqual({ username: 'minhanh', password: 'matkhau123' })
  })

  it('nút hiện/ẩn mật khẩu dùng được bằng bàn phím', async () => {
    server.use(...guestHandlers())
    renderApp('/login')
    const user = userEvent.setup()

    const password = await screen.findByLabelText('Mật khẩu')
    expect(password).toHaveAttribute('type', 'password')
    screen.getByRole('button', { name: 'Hiện mật khẩu' }).focus()
    await user.keyboard('{Enter}')
    expect(password).toHaveAttribute('type', 'text')
    expect(screen.getByRole('button', { name: 'Ẩn mật khẩu' })).toHaveFocus()
  })

  it('có liên kết sang Đăng ký với chính tả đã sửa', async () => {
    server.use(...guestHandlers())
    renderApp('/login')

    expect(await screen.findByText('Chưa có tài khoản?')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Đăng ký tài khoản' })).toHaveAttribute('href', '/register')
  })
})
