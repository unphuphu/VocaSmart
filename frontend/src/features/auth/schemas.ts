import { z } from 'zod'

import { authMessages } from '@/features/auth/messages'

/** Giới hạn theo kiến trúc mục 11 (khớp RegisterRequest/LoginRequest ở backend). */
const e = authMessages.errors

export const USERNAME_PATTERN = /^[a-z0-9._]{3,30}$/

export const loginSchema = z.object({
  // Không kiểm tra định dạng khi đăng nhập: sai thì backend trả lỗi chung, không lộ trường nào sai.
  username: z.string().trim().min(1, e.usernameRequired).max(128, e.usernameInvalid),
  password: z.string().min(1, e.passwordRequired).max(128, e.passwordTooLong),
})

export type LoginValues = z.output<typeof loginSchema>

const registerBase = z.object({
  displayName: z.string().trim().min(1, e.displayNameRequired).max(60, e.displayNameTooLong),
  username: z.string().trim().toLowerCase().min(1, e.usernameRequired).regex(USERNAME_PATTERN, e.usernameInvalid),
  password: z.string().min(1, e.passwordRequired).min(8, e.passwordTooShort).max(128, e.passwordTooLong),
  inviteCode: z.string().trim().max(100, e.inviteCodeTooLong),
})

export function registerSchema(inviteRequired: boolean) {
  return inviteRequired
    ? registerBase.extend({
        inviteCode: z.string().trim().min(1, e.inviteCodeRequired).max(100, e.inviteCodeTooLong),
      })
    : registerBase
}

export type RegisterInput = z.input<typeof registerBase>
export type RegisterValues = z.output<typeof registerBase>
