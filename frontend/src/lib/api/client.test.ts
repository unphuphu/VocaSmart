import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { ApiError, apiRequest, NETWORK_ERROR, UNKNOWN_ERROR } from '@/lib/api/client'
import { server } from '@/test/server'

const problem = (status: number, code: string, errors?: Record<string, string>) =>
  HttpResponse.json({ type: 'about:blank', status, title: 'x', code, ...(errors ? { errors } : {}) }, { status })

describe('apiRequest', () => {
  it('gửi header X-XSRF-TOKEN đọc từ cookie với request thay đổi dữ liệu', async () => {
    document.cookie = 'XSRF-TOKEN=token-1; path=/'
    let header: string | null = null
    server.use(
      http.post('/api/v1/categories', ({ request }) => {
        header = request.headers.get('X-XSRF-TOKEN')
        return HttpResponse.json({ id: 'c1' }, { status: 201 })
      }),
    )

    const result = await apiRequest<{ id: string }>('/categories', { method: 'POST', body: { name: 'A' } })

    expect(result).toEqual({ id: 'c1' })
    expect(header).toBe('token-1')
  })

  it('đọc lại cookie trước mỗi request vì token đổi sau đăng nhập', async () => {
    const seen: (string | null)[] = []
    server.use(
      http.post('/api/v1/x', ({ request }) => {
        seen.push(request.headers.get('X-XSRF-TOKEN'))
        return new HttpResponse(null, { status: 204 })
      }),
    )

    document.cookie = 'XSRF-TOKEN=old; path=/'
    await apiRequest('/x', { method: 'POST' })
    document.cookie = 'XSRF-TOKEN=new; path=/'
    await apiRequest('/x', { method: 'POST' })

    expect(seen).toEqual(['old', 'new'])
  })

  it('không gửi header CSRF với GET', async () => {
    document.cookie = 'XSRF-TOKEN=token-1; path=/'
    let header: string | null = 'chưa gọi'
    server.use(
      http.get('/api/v1/me', ({ request }) => {
        header = request.headers.get('X-XSRF-TOKEN')
        return HttpResponse.json({ ok: true })
      }),
    )

    await apiRequest('/me')

    expect(header).toBeNull()
  })

  it('khi CSRF_INVALID thì lấy token mới và thử lại đúng 1 lần', async () => {
    document.cookie = 'XSRF-TOKEN=stale; path=/'
    const tokens: (string | null)[] = []
    let csrfCalls = 0
    server.use(
      http.get('/api/v1/auth/csrf', () => {
        csrfCalls++
        document.cookie = 'XSRF-TOKEN=fresh; path=/'
        return HttpResponse.json({ inviteRequired: false })
      }),
      http.delete('/api/v1/words/1', ({ request }) => {
        const token = request.headers.get('X-XSRF-TOKEN')
        tokens.push(token)
        return token === 'fresh' ? new HttpResponse(null, { status: 204 }) : problem(403, 'CSRF_INVALID')
      }),
    )

    await expect(apiRequest('/words/1', { method: 'DELETE' })).resolves.toBeUndefined()

    expect(csrfCalls).toBe(1)
    expect(tokens).toEqual(['stale', 'fresh'])
  })

  it('không thử lại lần thứ hai nếu vẫn CSRF_INVALID', async () => {
    let attempts = 0
    server.use(
      http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })),
      http.post('/api/v1/x', () => {
        attempts++
        return problem(403, 'CSRF_INVALID')
      }),
    )

    await expect(apiRequest('/x', { method: 'POST' })).rejects.toMatchObject({ code: 'CSRF_INVALID' })
    expect(attempts).toBe(2)
  })

  it('parse ProblemDetail thành ApiError có status, code và lỗi từng trường', async () => {
    server.use(
      http.post('/api/v1/auth/register', () =>
        problem(400, 'VALIDATION_ERROR', { username: 'Pattern', password: 'Size' }),
      ),
    )

    const error = await apiRequest('/auth/register', { method: 'POST', body: {} }).catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: { username: 'Pattern', password: 'Size' },
    })
  })

  it('đọc header Retry-After dạng số giây vào ApiError', async () => {
    server.use(
      http.post('/api/v1/auth/login', () =>
        HttpResponse.json(
          { status: 429, code: 'TOO_MANY_ATTEMPTS' },
          { status: 429, headers: { 'Retry-After': '540' } },
        ),
      ),
    )

    await expect(apiRequest('/auth/login', { method: 'POST', body: {} })).rejects.toMatchObject({
      code: 'TOO_MANY_ATTEMPTS',
      retryAfterSeconds: 540,
    })
  })

  it('response lỗi không phải ProblemDetail thành UNKNOWN_ERROR', async () => {
    server.use(http.get('/api/v1/x', () => new HttpResponse('<html>Bad gateway</html>', { status: 502 })))

    await expect(apiRequest('/x')).rejects.toMatchObject({ status: 502, code: UNKNOWN_ERROR })
  })

  it('lỗi mạng thành NETWORK_ERROR', async () => {
    server.use(http.get('/api/v1/x', () => HttpResponse.error()))

    await expect(apiRequest('/x')).rejects.toMatchObject({ status: 0, code: NETWORK_ERROR })
  })

  it('204 trả undefined', async () => {
    server.use(http.post('/api/v1/auth/logout', () => new HttpResponse(null, { status: 204 })))

    await expect(apiRequest('/auth/logout', { method: 'POST' })).resolves.toBeUndefined()
  })
})
