/** Khóa `localStorage` ghi người dùng đã xem thông báo quyền riêng tư trước lần ghi âm đầu (kiến trúc mục 9.5). */
export const PRIVACY_NOTICE_KEY = 'vocasmart.shadowing.privacyNoticeSeen'

export function privacyNoticeSeen(): boolean {
  try {
    return localStorage.getItem(PRIVACY_NOTICE_KEY) === '1'
  } catch {
    return false
  }
}

export function markPrivacyNoticeSeen(): void {
  try {
    localStorage.setItem(PRIVACY_NOTICE_KEY, '1')
  } catch {
    // localStorage bị chặn: lần sau hiện lại thông báo, không ảnh hưởng ghi âm.
  }
}
