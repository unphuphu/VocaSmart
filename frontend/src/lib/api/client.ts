/**
 * Mọi lời gọi API đi qua file này (kiến trúc mục 9.1). Component không gọi fetch trực tiếp; mỗi feature
 * bọc client trong features/<feature>/api.ts và hooks.ts.
 *
 * - Chỉ gọi /api/v1/... trên chính origin của trang (kiến trúc mục 3.2).
 * - Đọc lại cookie XSRF-TOKEN trước mỗi request thay đổi dữ liệu, vì token đổi sau đăng nhập/đăng xuất (mục 6.2).
 * - Gặp CSRF_INVALID thì lấy token mới qua GET /auth/csrf và thử lại đúng 1 lần (mục 5.5).
 * - Lỗi trả về là ProblemDetail có `code`; ném ApiError để UI chọn câu tiếng Việt theo mã (lib/errors.ts).
 */

export const API_BASE = '/api/v1'

export const CSRF_COOKIE = 'XSRF-TOKEN'
export const CSRF_HEADER = 'X-XSRF-TOKEN'
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS'])

export type FieldErrors = Record<string, string>

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly errors: FieldErrors
  /** Số giây phải chờ, đọc từ header `Retry-After` (ví dụ `TOO_MANY_ATTEMPTS`). */
  readonly retryAfterSeconds: number | undefined

  constructor(status: number, code: string, errors: FieldErrors = {}, retryAfterSeconds?: number) {
    super(code)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.errors = errors
    this.retryAfterSeconds = retryAfterSeconds
  }
}

/** Lỗi mạng hoặc máy chủ không phản hồi (không có ProblemDetail). */
export const NETWORK_ERROR = 'NETWORK_ERROR'
/** Response lỗi nhưng không đúng dạng ProblemDetail (ví dụ trang lỗi của proxy). */
export const UNKNOWN_ERROR = 'UNKNOWN_ERROR'

export interface RequestOptions {
  method?: string
  body?: unknown
  signal?: AbortSignal
}

export function readCookie(name: string): string | null {
  const prefix = `${name}=`
  for (const part of document.cookie.split(';')) {
    const cookie = part.trim()
    if (cookie.startsWith(prefix)) {
      return decodeURIComponent(cookie.slice(prefix.length))
    }
  }
  return null
}

/** Khởi tạo cookie XSRF-TOKEN; gọi khi ứng dụng khởi động và khi cần token mới. */
export async function ensureCsrfToken(): Promise<void> {
  await send('/auth/csrf', { method: 'GET' })
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase()
  try {
    return await send<T>(path, { ...options, method })
  } catch (error) {
    if (error instanceof ApiError && error.code === 'CSRF_INVALID' && !SAFE_METHODS.has(method)) {
      await ensureCsrfToken()
      return send<T>(path, { ...options, method })
    }
    throw error
  }
}

async function send<T>(path: string, options: RequestOptions & { method: string }): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' })
  let body: string | undefined
  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json')
    body = JSON.stringify(options.body)
  }
  if (!SAFE_METHODS.has(options.method)) {
    const token = readCookie(CSRF_COOKIE)
    if (token) {
      headers.set(CSRF_HEADER, token)
    }
  }

  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: options.method,
      headers,
      body,
      credentials: 'same-origin',
      signal: options.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error
    }
    throw new ApiError(0, NETWORK_ERROR)
  }

  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}

export async function toApiError(response: Response): Promise<ApiError> {
  const retryAfter = parseRetryAfter(response.headers.get('Retry-After'))
  try {
    const problem = (await response.json()) as { code?: unknown; errors?: unknown }
    const code = typeof problem.code === 'string' ? problem.code : UNKNOWN_ERROR
    const errors = isFieldErrors(problem.errors) ? problem.errors : {}
    return new ApiError(response.status, code, errors, retryAfter)
  } catch {
    return new ApiError(response.status, UNKNOWN_ERROR, {}, retryAfter)
  }
}

/** Backend chỉ gửi `Retry-After` dạng số giây; dạng ngày giờ HTTP không dùng nên bỏ qua. */
function parseRetryAfter(value: string | null): number | undefined {
  if (!value || !/^\d+$/.test(value.trim())) {
    return undefined
  }
  return Number(value.trim())
}

function isFieldErrors(value: unknown): value is FieldErrors {
  return (
    typeof value === 'object' &&
    value !== null &&
    Object.values(value).every((entry) => typeof entry === 'string')
  )
}
