import { http, HttpResponse } from 'msw'

import { ME, problem } from '@/test/authHandlers'

type Body = Record<string, unknown>

/**
 * API cài đặt (Task 30) trong bộ nhớ: lưu body đã gửi để test kiểm tra. `password` là mật khẩu hiện tại hợp lệ.
 * Xóa tài khoản xong thì `/auth/me` trả 401 như backend thật.
 */
export function settingsHandlers({ password = 'matkhau123', theme = 'SYSTEM' } = {}) {
  const state = {
    me: { ...ME, theme } as Body,
    settingsRequests: [] as Body[],
    passwordRequests: [] as Body[],
    deleteRequests: [] as Body[],
    deleted: false,
  }
  const handlers = [
    http.get('/api/v1/auth/me', () =>
      state.deleted ? problem(401, 'UNAUTHENTICATED') : HttpResponse.json(state.me),
    ),
    http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })),
    http.patch('/api/v1/users/me/settings', async ({ request }) => {
      const body = (await request.json()) as Body
      state.settingsRequests.push(body)
      if (typeof body.timezone === 'string' && body.timezone.startsWith('Invalid/')) {
        return problem(400, 'VALIDATION_ERROR', { timezone: 'Múi giờ không hợp lệ' })
      }
      state.me = { ...state.me, ...body }
      return HttpResponse.json(state.me)
    }),
    http.post('/api/v1/users/me/password', async ({ request }) => {
      const body = (await request.json()) as Body
      state.passwordRequests.push(body)
      if (body.currentPassword !== password) {
        return problem(400, 'INVALID_PASSWORD')
      }
      return new HttpResponse(null, { status: 204 })
    }),
    http.delete('/api/v1/users/me', async ({ request }) => {
      const body = (await request.json()) as Body
      state.deleteRequests.push(body)
      if (body.password !== password) {
        return problem(400, 'INVALID_PASSWORD')
      }
      state.deleted = true
      return new HttpResponse(null, { status: 204 })
    }),
  ]
  return { handlers, state }
}
