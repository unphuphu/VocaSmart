import { http, HttpResponse } from 'msw'

export const ME = {
  displayName: 'Minh Anh',
  initials: 'MA',
  dailyGoal: 25,
  timezone: 'Asia/Ho_Chi_Minh',
  theme: 'SYSTEM',
  streak: 3,
  today: '2026-12-05',
  features: { translation: false, chat: false, shadowing: false },
  inviteRequired: false,
}

export function problem(status: number, code: string, errors?: Record<string, string>) {
  return HttpResponse.json(
    { type: 'about:blank', status, title: code, code, ...(errors ? { errors } : {}) },
    { status },
  )
}

/** Chưa đăng nhập: /me trả 401, /csrf trả cấu hình mã mời. */
export function guestHandlers({ inviteRequired = false } = {}) {
  return [
    http.get('/api/v1/auth/me', () => problem(401, 'UNAUTHENTICATED')),
    http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired })),
  ]
}

export function signedInHandlers() {
  return [
    http.get('/api/v1/auth/me', () => HttpResponse.json(ME)),
    http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })),
  ]
}
