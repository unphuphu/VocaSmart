import { apiRequest } from '@/lib/api/client'

export interface CsrfResponse {
  inviteRequired: boolean
}

/** GET /auth/csrf: đặt cookie XSRF-TOKEN và cho biết đăng ký có cần mã mời không (kiến trúc mục 5.2). */
export function fetchCsrf(signal?: AbortSignal): Promise<CsrfResponse> {
  return apiRequest<CsrfResponse>('/auth/csrf', { signal })
}
