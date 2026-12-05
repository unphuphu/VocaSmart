import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

export type Me = components['schemas']['MeResponse']
export type LoginRequest = components['schemas']['LoginRequest']
export type RegisterRequest = components['schemas']['RegisterRequest']

export interface CsrfResponse {
  inviteRequired: boolean
}

/** Đặt cookie XSRF-TOKEN và cho biết đăng ký có cần mã mời không (kiến trúc mục 5.2). */
export function fetchCsrf(signal?: AbortSignal): Promise<CsrfResponse> {
  return apiRequest<CsrfResponse>('/auth/csrf', { signal })
}

export function fetchMe(signal?: AbortSignal): Promise<Me> {
  return apiRequest<Me>('/auth/me', { signal })
}

export function login(body: LoginRequest): Promise<Me> {
  return apiRequest<Me>('/auth/login', { method: 'POST', body })
}

export function register(body: RegisterRequest): Promise<Me> {
  return apiRequest<Me>('/auth/register', { method: 'POST', body })
}

export function logout(): Promise<void> {
  return apiRequest<void>('/auth/logout', { method: 'POST' })
}
