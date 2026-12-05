import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { guestHandlers, ME, problem, signedInHandlers } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('RequireAuth', () => {
  it('chưa đăng nhập thì chuyển về Đăng nhập', async () => {
    server.use(...guestHandlers())
    const { router } = renderApp('/')

    expect(await screen.findByRole('heading', { name: 'Đăng nhập' })).toBeInTheDocument()
    expect(currentUrl(router)).toBe('/login')
  })

  it('giữ trang đang mở trong `next`', async () => {
    server.use(...guestHandlers())
    const { router } = renderApp('/?tab=today')

    await screen.findByRole('heading', { name: 'Đăng nhập' })
    expect(currentUrl(router)).toBe('/login?next=%2F%3Ftab%3Dtoday')
  })

  it('đã đăng nhập thì hiện trang', async () => {
    server.use(...signedInHandlers())
    renderApp('/')

    expect(await screen.findByRole('heading', { name: 'Chào Minh Anh' })).toBeInTheDocument()
  })

  it('đã đăng nhập mà vào /login thì về /', async () => {
    server.use(...signedInHandlers())
    const { router } = renderApp('/login')

    await screen.findByRole('heading', { name: 'Chào Minh Anh' })
    expect(currentUrl(router)).toBe('/')
  })

  it('máy chủ lỗi thì hiện lỗi kèm nút thử lại, không đẩy về Đăng nhập', async () => {
    let calls = 0
    server.use(
      http.get('/api/v1/auth/me', () => {
        calls++
        return calls === 1 ? problem(500, 'INTERNAL_ERROR') : HttpResponse.json(ME)
      }),
    )
    renderApp('/')
    const user = userEvent.setup()

    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra')
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('heading', { name: 'Chào Minh Anh' })).toBeInTheDocument()
  })

  it('đăng xuất thì xóa phiên và về Đăng nhập', async () => {
    let signedIn = true
    server.use(
      http.get('/api/v1/auth/me', () => (signedIn ? HttpResponse.json(ME) : problem(401, 'UNAUTHENTICATED'))),
      http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })),
      http.post('/api/v1/auth/logout', () => {
        signedIn = false
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { router } = renderApp('/')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Đăng xuất' }))

    expect(await screen.findByRole('heading', { name: 'Đăng nhập' })).toBeInTheDocument()
    await waitFor(() => expect(currentUrl(router)).toBe('/login'))
  })
})
