import type { Me } from '@/features/auth/api'
import { apiRequest } from '@/lib/api/client'

/** Giá trị `theme` theo `MeResponse` (enum `Theme` ở backend). */
export type Theme = NonNullable<Me['theme']>

// TODO(Task 30): thay ba kiểu dưới bằng kiểu sinh từ OpenAPI (`npm run gen:api`) khi API cài đặt đã merge.
export interface UpdateSettingsRequest {
  displayName?: string
  /** 1–200 */
  dailyGoal?: number
  /** Múi giờ IANA, ví dụ `Asia/Ho_Chi_Minh`. */
  timezone?: string
  theme?: Theme
}

export interface ChangePasswordRequest {
  currentPassword: string
  newPassword: string
}

export interface DeleteAccountRequest {
  password: string
}

/** Lưu cài đặt; trả hồ sơ người dùng giống `GET /auth/me`. */
export function updateSettings(body: UpdateSettingsRequest): Promise<Me> {
  return apiRequest<Me>('/users/me/settings', { method: 'PATCH', body })
}

export function changePassword(body: ChangePasswordRequest): Promise<void> {
  return apiRequest<void>('/users/me/password', { method: 'POST', body })
}

export function deleteAccount(body: DeleteAccountRequest): Promise<void> {
  return apiRequest<void>('/users/me', { method: 'DELETE', body })
}
