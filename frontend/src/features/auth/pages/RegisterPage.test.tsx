import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { guestHandlers, ME, problem } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

async function fillForm(user: ReturnType<typeof userEvent.setup>) {
  await user.type(await screen.findByLabelText('Họ và tên'), 'Minh Anh')
  await user.type(screen.getByLabelText('Tên đăng nhập'), 'MinhAnh')
  await user.type(screen.getByLabelText('Mật khẩu'), 'matkhau123')
}

describe('RegisterPage', () => {
  it('không có ô Mã mời khi hệ thống không bật mã mời; đăng ký xong vào thẳng /', async () => {
    let body: unknown
    server.use(
      ...guestHandlers(),
      http.post('/api/v1/auth/register', async ({ request }) => {
        body = await request.json()
        return HttpResponse.json(ME, { status: 201 })
      }),
    )
    const { router } = renderApp('/register')
    const user = userEvent.setup()

    await fillForm(user)
    expect(screen.queryByLabelText('Mã mời')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Đăng ký tài khoản' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/'))
    expect(await screen.findByRole('heading', { name: 'Chào Minh Anh' })).toBeInTheDocument()
    expect(body).toEqual({ displayName: 'Minh Anh', username: 'minhanh', password: 'matkhau123' })
  })

  it('có ô Mã mời bắt buộc khi inviteRequired; sai mã thì báo ở ô đó', async () => {
    server.use(
      ...guestHandlers({ inviteRequired: true }),
      http.post('/api/v1/auth/register', () => problem(403, 'INVITE_CODE_INVALID')),
    )
    renderApp('/register')
    const user = userEvent.setup()

    await fillForm(user)
    await user.click(screen.getByRole('button', { name: 'Đăng ký tài khoản' }))
    const invite = screen.getByLabelText('Mã mời')
    expect(invite).toHaveAccessibleDescription('Vui lòng nhập mã mời.')

    await user.type(invite, 'sai-ma')
    await user.click(screen.getByRole('button', { name: 'Đăng ký tài khoản' }))

    await waitFor(() => expect(invite).toHaveAccessibleDescription('Mã mời không đúng.'))
    expect(invite).toHaveFocus()
  })

  it('tên đăng nhập đã có người dùng thì báo ở ô tên đăng nhập', async () => {
    server.use(...guestHandlers(), http.post('/api/v1/auth/register', () => problem(409, 'USERNAME_TAKEN')))
    renderApp('/register')
    const user = userEvent.setup()

    await fillForm(user)
    await user.click(screen.getByRole('button', { name: 'Đăng ký tài khoản' }))

    const username = screen.getByLabelText('Tên đăng nhập')
    await waitFor(() => expect(username).toHaveAccessibleDescription('Tên đăng nhập này đã có người dùng.'))
    expect(username).toHaveFocus()
  })

  it('báo lỗi định dạng tên đăng nhập trước khi gửi', async () => {
    server.use(...guestHandlers())
    renderApp('/register')
    const user = userEvent.setup()

    await user.type(await screen.findByLabelText('Tên đăng nhập'), 'minh anh')
    await user.click(screen.getByRole('button', { name: 'Đăng ký tài khoản' }))

    expect(screen.getByLabelText('Tên đăng nhập')).toHaveAccessibleDescription(
      'Tên đăng nhập dài 3–30 ký tự, chỉ gồm chữ thường không dấu, số, dấu chấm và gạch dưới.',
    )
    expect(screen.getByLabelText('Họ và tên')).toHaveAccessibleDescription('Vui lòng nhập họ và tên.')
  })

  it('không tải được cấu hình thì báo lỗi và cho thử lại', async () => {
    let calls = 0
    server.use(
      http.get('/api/v1/auth/me', () => problem(401, 'UNAUTHENTICATED')),
      http.get('/api/v1/auth/csrf', () => {
        calls++
        return calls === 1 ? HttpResponse.error() : HttpResponse.json({ inviteRequired: false })
      }),
    )
    renderApp('/register')
    const user = userEvent.setup()

    expect(await screen.findByRole('alert')).toHaveTextContent('Không kết nối được máy chủ')
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByLabelText('Họ và tên')).toBeInTheDocument()
  })
})
