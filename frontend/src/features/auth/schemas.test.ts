import { describe, expect, it } from 'vitest'

import { authMessages } from '@/features/auth/messages'
import { loginSchema, registerSchema } from '@/features/auth/schemas'

const e = authMessages.errors

function firstErrors(result: { success: boolean; error?: { issues: { path: PropertyKey[]; message: string }[] } }) {
  const map: Record<string, string> = {}
  for (const issue of result.error?.issues ?? []) {
    const key = String(issue.path[0])
    map[key] ??= issue.message
  }
  return map
}

const validRegister = { displayName: 'Minh Anh', username: 'minh.anh_1', password: '12345678', inviteCode: '' }

describe('loginSchema', () => {
  it('báo thiếu từng trường bằng chữ rõ ràng', () => {
    const result = loginSchema.safeParse({ username: '   ', password: '' })
    expect(firstErrors(result)).toEqual({ username: e.usernameRequired, password: e.passwordRequired })
  })

  it('không kiểm tra định dạng tên khi đăng nhập', () => {
    expect(loginSchema.safeParse({ username: 'Tên Có Dấu', password: 'x' }).success).toBe(true)
  })
})

describe('registerSchema', () => {
  it('nhận dữ liệu hợp lệ, cắt khoảng trắng và đổi tên đăng nhập sang chữ thường', () => {
    const result = registerSchema(false).parse({ ...validRegister, displayName: '  Minh Anh ', username: ' Minh.Anh ' })
    expect(result.displayName).toBe('Minh Anh')
    expect(result.username).toBe('minh.anh')
  })

  it.each([
    ['ab', e.usernameInvalid],
    ['a'.repeat(31), e.usernameInvalid],
    ['minh anh', e.usernameInvalid],
    ['minh-anh', e.usernameInvalid],
    ['nguyễn', e.usernameInvalid],
    ['', e.usernameRequired],
  ])('tên đăng nhập "%s" bị từ chối', (username, message) => {
    expect(firstErrors(registerSchema(false).safeParse({ ...validRegister, username })).username).toBe(message)
  })

  it('giới hạn họ tên 1–60 và mật khẩu 8–128 ký tự', () => {
    const errors = firstErrors(
      registerSchema(false).safeParse({ ...validRegister, displayName: 'a'.repeat(61), password: '1234567' }),
    )
    expect(errors).toEqual({ displayName: e.displayNameTooLong, password: e.passwordTooShort })
    expect(firstErrors(registerSchema(false).safeParse({ ...validRegister, password: 'a'.repeat(129) })).password).toBe(
      e.passwordTooLong,
    )
    expect(registerSchema(false).safeParse({ ...validRegister, displayName: 'a'.repeat(60) }).success).toBe(true)
  })

  it('bắt buộc mã mời chỉ khi hệ thống bật mã mời', () => {
    expect(registerSchema(false).safeParse(validRegister).success).toBe(true)
    expect(firstErrors(registerSchema(true).safeParse(validRegister)).inviteCode).toBe(e.inviteCodeRequired)
    expect(registerSchema(true).safeParse({ ...validRegister, inviteCode: ' abc ' }).success).toBe(true)
  })
})
