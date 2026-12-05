const AUTH_PAGES = ['/login', '/register']

/**
 * Chỉ nhận đường dẫn nội bộ cho tham số `next` để tránh chuyển hướng sang trang ngoài (open redirect).
 * `//host` và `/\host` bị trình duyệt hiểu là URL tuyệt đối nên bị loại.
 */
export function safeNext(raw: string | null | undefined): string {
  if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.startsWith('/\\')) {
    return '/'
  }
  const path = raw.split(/[?#]/)[0]
  if (path && AUTH_PAGES.includes(path)) {
    return '/'
  }
  return raw
}
