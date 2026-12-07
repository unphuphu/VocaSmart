/**
 * Đọc Server-Sent Events qua `fetch` + `ReadableStream` (kiến trúc mục 8.4). Không dùng `EventSource` vì cần
 * POST và header CSRF.
 *
 * - Lỗi HTTP trước khi mở stream (4xx/5xx kèm ProblemDetail) ném `ApiError` như `apiRequest`.
 * - Mất kết nối giữa chừng ném `ApiError(0, NETWORK_ERROR)`; hủy bằng `AbortSignal` ném `AbortError`.
 * - Khung SSE theo chuẩn WHATWG: dòng trống phân tách event, nhiều dòng `data` nối bằng `\n`, dòng bắt đầu bằng
 *   `:` là comment, `\r\n`/`\r`/`\n` đều là xuống dòng, chunk có thể bị cắt ở bất kỳ byte nào.
 */
import {
  API_BASE,
  ApiError,
  CSRF_COOKIE,
  CSRF_HEADER,
  NETWORK_ERROR,
  UNKNOWN_ERROR,
  ensureCsrfToken,
  readCookie,
  toApiError,
} from '@/lib/api/client'

export interface SseEvent {
  /** Tên event; mặc định `message` khi khung không có dòng `event:`. */
  event: string
  /** Giá trị `data`, các dòng `data` nối bằng `\n`. */
  data: string
  id?: string
}

export interface PostSseOptions {
  body?: unknown
  signal?: AbortSignal
}

/** Tách luồng byte thành các event SSE. Event dở dang khi stream kết thúc (thiếu dòng trống) bị bỏ, đúng chuẩn. */
export async function* parseSseStream(stream: ReadableStream<Uint8Array>): AsyncGenerator<SseEvent> {
  const reader = stream.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let current = emptyFrame()
  // `\r` cuối chunk có thể là nửa đầu của `\r\n`; nếu chunk sau mở đầu bằng `\n` thì bỏ nó đi.
  let pendingCarriageReturn = false

  try {
    for (;;) {
      const { done, value } = await reader.read()
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      if (pendingCarriageReturn && buffer.startsWith('\n')) buffer = buffer.slice(1)
      if (buffer !== '') pendingCarriageReturn = false

      let lineEnd = findLineEnd(buffer)
      while (lineEnd !== null) {
        const line = buffer.slice(0, lineEnd.index)
        buffer = buffer.slice(lineEnd.index + lineEnd.length)
        if (lineEnd.length === 1 && lineEnd.char === '\r' && buffer === '') pendingCarriageReturn = true

        if (line === '') {
          const event = flush(current)
          current = emptyFrame()
          if (event) yield event
        } else {
          applyLine(current, line)
        }
        lineEnd = findLineEnd(buffer)
      }
      if (done) return
    }
  } finally {
    // Consumer thoát sớm (break, throw, hủy) thì đóng nguồn để kết nối được giải phóng.
    await reader.cancel().catch(() => undefined)
  }
}

/** POST JSON rồi đọc phản hồi `text/event-stream`. Generator kết thúc khi server đóng stream. */
export async function* postSse(path: string, options: PostSseOptions = {}): AsyncGenerator<SseEvent> {
  let response: Response
  try {
    response = await openStream(path, options)
  } catch (error) {
    if (error instanceof ApiError && error.code === 'CSRF_INVALID') {
      await ensureCsrfToken()
      response = await openStream(path, options)
    } else {
      throw error
    }
  }

  if (!response.body) {
    throw new ApiError(response.status, UNKNOWN_ERROR)
  }
  try {
    for await (const event of parseSseStream(response.body)) {
      yield event
    }
  } catch (error) {
    if (error instanceof ApiError || isAbort(error)) throw error
    throw new ApiError(0, NETWORK_ERROR)
  }
}

async function openStream(path: string, { body, signal }: PostSseOptions): Promise<Response> {
  const headers = new Headers({ Accept: 'text/event-stream' })
  if (body !== undefined) headers.set('Content-Type', 'application/json')
  const token = readCookie(CSRF_COOKIE)
  if (token) headers.set(CSRF_HEADER, token)

  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: 'POST',
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: 'same-origin',
      signal,
    })
  } catch (error) {
    if (isAbort(error)) throw error
    throw new ApiError(0, NETWORK_ERROR)
  }
  if (!response.ok) throw await toApiError(response)
  return response
}

function isAbort(error: unknown): boolean {
  return error instanceof Error && error.name === 'AbortError'
}

interface Frame {
  event: string
  data: string[]
  id: string | undefined
}

function emptyFrame(): Frame {
  return { event: '', data: [], id: undefined }
}

function flush(frame: Frame): SseEvent | null {
  if (frame.data.length === 0) return null
  const event: SseEvent = { event: frame.event || 'message', data: frame.data.join('\n') }
  if (frame.id !== undefined) event.id = frame.id
  return event
}

function applyLine(frame: Frame, line: string): void {
  if (line.startsWith(':')) return
  const colon = line.indexOf(':')
  const field = colon === -1 ? line : line.slice(0, colon)
  let value = colon === -1 ? '' : line.slice(colon + 1)
  if (value.startsWith(' ')) value = value.slice(1)

  if (field === 'event') frame.event = value
  else if (field === 'data') frame.data.push(value)
  else if (field === 'id' && !value.includes('\0')) frame.id = value
}

/** Vị trí xuống dòng đầu tiên. `\r` cuối buffer chưa biết có kèm `\n` hay không nên coi là xuống dòng đơn. */
function findLineEnd(buffer: string): { index: number; length: number; char: string } | null {
  for (let i = 0; i < buffer.length; i += 1) {
    const char = buffer[i]!
    if (char === '\n') return { index: i, length: 1, char }
    if (char === '\r') {
      return buffer[i + 1] === '\n' ? { index: i, length: 2, char } : { index: i, length: 1, char }
    }
  }
  return null
}
