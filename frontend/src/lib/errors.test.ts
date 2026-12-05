import { describe, expect, it } from 'vitest'

import { ApiError, NETWORK_ERROR } from '@/lib/api/client'
import { errorMessage, messageForCode } from '@/lib/errors'

describe('errors', () => {
  it('map mã lỗi của backend sang câu tiếng Việt', () => {
    expect(messageForCode('INVALID_CREDENTIALS')).toBe('Tên đăng nhập hoặc mật khẩu không đúng.')
    expect(messageForCode('TOO_MANY_ATTEMPTS')).toBe(
      'Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 15 phút.',
    )
    expect(messageForCode(NETWORK_ERROR)).toContain('Không kết nối được máy chủ')
  })

  it('mã lạ dùng câu dự phòng', () => {
    expect(messageForCode('SOMETHING_NEW')).toBe('Đã có lỗi xảy ra, vui lòng thử lại.')
  })

  it('errorMessage nhận ApiError hoặc lỗi bất kỳ', () => {
    expect(errorMessage(new ApiError(404, 'NOT_FOUND'))).toBe('Không tìm thấy nội dung này.')
    expect(errorMessage(new Error('boom'))).toBe('Đã có lỗi xảy ra, vui lòng thử lại.')
  })
})
