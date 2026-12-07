import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { ApiError, NETWORK_ERROR } from '@/lib/api/client'
import { parseSseStream, postSse, type SseEvent } from '@/lib/api/sse'
import { problem } from '@/test/authHandlers'
import { server } from '@/test/server'

const encoder = new TextEncoder()

function streamOf(chunks: Array<string | Uint8Array>): ReadableStream<Uint8Array> {
  return new ReadableStream({
    start(controller) {
      for (const chunk of chunks) controller.enqueue(typeof chunk === 'string' ? encoder.encode(chunk) : chunk)
      controller.close()
    },
  })
}

async function collect(iterable: AsyncIterable<SseEvent>): Promise<SseEvent[]> {
  const events: SseEvent[] = []
  for await (const event of iterable) events.push(event)
  return events
}

const parse = (...chunks: Array<string | Uint8Array>) => collect(parseSseStream(streamOf(chunks)))

describe('parseSseStream', () => {
  it('tách nhiều event theo dòng trống', async () => {
    const events = await parse('event: ready\ndata: {}\n\nevent: delta\ndata: {"text":"Hi"}\n\n')
    expect(events).toEqual([
      { event: 'ready', data: '{}' },
      { event: 'delta', data: '{"text":"Hi"}' },
    ])
  })

  it('ghép dữ liệu khi chunk bị cắt ở giữa dòng, giữa tên field và giữa dòng trống', async () => {
    const text = 'event: delta\ndata: {"text":"Hello"}\n\nevent: done\ndata: {}\n\n'
    // Cắt từng ký tự: trường hợp xấu nhất.
    const events = await parse(...text.split(''))
    expect(events).toEqual([
      { event: 'delta', data: '{"text":"Hello"}' },
      { event: 'done', data: '{}' },
    ])
  })

  it('nối nhiều dòng data bằng xuống dòng', async () => {
    const events = await parse('data: dòng một\ndata: dòng hai\ndata:\ndata: dòng bốn\n\n')
    expect(events).toEqual([{ event: 'message', data: 'dòng một\ndòng hai\n\ndòng bốn' }])
  })

  it('bỏ qua comment, field lạ và event không có data', async () => {
    const events = await parse(': keep-alive\n\nretry: 3000\n\nevent: delta\n: ghi chú giữa khung\ndata: x\nfoo: bar\n\n')
    expect(events).toEqual([{ event: 'delta', data: 'x' }])
  })

  it('chỉ bỏ một dấu cách đầu giá trị và nhận field không có dấu hai chấm', async () => {
    const events = await parse('data:không cách\n\ndata:  hai cách\n\ndata\n\n')
    expect(events).toEqual([
      { event: 'message', data: 'không cách' },
      { event: 'message', data: ' hai cách' },
      { event: 'message', data: '' },
    ])
  })

  it('hiểu \\r\\n và \\r, kể cả khi \\r\\n bị cắt giữa hai chunk', async () => {
    expect(await parse('event: a\r\ndata: 1\r\n\r\n')).toEqual([{ event: 'a', data: '1' }])
    expect(await parse('event: b\rdata: 2\r\r')).toEqual([{ event: 'b', data: '2' }])
    expect(await parse('event: c\r', '\ndata: 3\r', '\n\r', '\n')).toEqual([{ event: 'c', data: '3' }])
  })

  it('giữ id của event', async () => {
    expect(await parse('id: 42\nevent: done\ndata: {}\n\n')).toEqual([{ event: 'done', data: '{}', id: '42' }])
  })

  it('ghép đúng ký tự UTF-8 nhiều byte bị cắt giữa chừng', async () => {
    const bytes = encoder.encode('event: delta\ndata: Chào bạn, ế ạ\n\n')
    const cut = bytes.indexOf(0xe1) + 1 // giữa ký tự "ế"
    const events = await parse(bytes.slice(0, cut), bytes.slice(cut))
    expect(events).toEqual([{ event: 'delta', data: 'Chào bạn, ế ạ' }])
  })

  it('bỏ event dở dang khi stream đóng trước dòng trống', async () => {
    expect(await parse('event: done\ndata: {}\n\nevent: delta\ndata: dở')).toEqual([{ event: 'done', data: '{}' }])
  })

  it('đóng nguồn khi consumer dừng sớm', async () => {
    let cancelled = false
    const stream = new ReadableStream<Uint8Array>({
      pull(controller) {
        controller.enqueue(encoder.encode('data: x\n\n'))
      },
      cancel() {
        cancelled = true
      },
    })
    for await (const event of parseSseStream(stream)) {
      expect(event.data).toBe('x')
      break
    }
    expect(cancelled).toBe(true)
  })
})

function sseResponse(chunks: string[], { delayMs = 0 }: { delayMs?: number } = {}) {
  const stream = new ReadableStream<Uint8Array>({
    async start(controller) {
      for (const chunk of chunks) {
        if (delayMs) await new Promise((resolve) => setTimeout(resolve, delayMs))
        controller.enqueue(encoder.encode(chunk))
      }
      controller.close()
    },
  })
  return new HttpResponse(stream, { headers: { 'Content-Type': 'text/event-stream' } })
}

describe('postSse', () => {
  it('gửi POST JSON kèm CSRF đọc lại từ cookie và trả các event theo thứ tự', async () => {
    document.cookie = 'XSRF-TOKEN=abc123'
    let seen: { csrf: string | null; accept: string | null; body: unknown; credentials: string } | undefined
    server.use(
      http.post('/api/v1/echo/stream', async ({ request }) => {
        seen = {
          csrf: request.headers.get('X-XSRF-TOKEN'),
          accept: request.headers.get('Accept'),
          body: await request.json(),
          credentials: request.credentials,
        }
        return sseResponse(['event: ready\ndata: {}\n\nevent: del', 'ta\ndata: {"text":"A"}\n\n'])
      }),
    )

    const events = await collect(postSse('/echo/stream', { body: { content: 'hi' } }))

    expect(events.map((event) => event.event)).toEqual(['ready', 'delta'])
    expect(seen).toMatchObject({ csrf: 'abc123', accept: 'text/event-stream', body: { content: 'hi' } })
  })

  it('đọc lại cookie CSRF ở mỗi lần gọi', async () => {
    const tokens: Array<string | null> = []
    server.use(
      http.post('/api/v1/echo/stream', ({ request }) => {
        tokens.push(request.headers.get('X-XSRF-TOKEN'))
        return sseResponse(['data: ok\n\n'])
      }),
    )
    document.cookie = 'XSRF-TOKEN=one'
    await collect(postSse('/echo/stream'))
    document.cookie = 'XSRF-TOKEN=two'
    await collect(postSse('/echo/stream'))
    expect(tokens).toEqual(['one', 'two'])
  })

  it('ném ApiError với mã của ProblemDetail khi lỗi HTTP trước khi mở stream', async () => {
    server.use(http.post('/api/v1/echo/stream', () => problem(429, 'AI_QUOTA_EXCEEDED')))

    const error = await collect(postSse('/echo/stream')).catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 429, code: 'AI_QUOTA_EXCEEDED' })
  })

  it('lấy CSRF mới và thử lại đúng một lần khi CSRF_INVALID', async () => {
    let posts = 0
    server.use(
      http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })),
      http.post('/api/v1/echo/stream', () => {
        posts += 1
        return posts === 1 ? problem(403, 'CSRF_INVALID') : sseResponse(['data: ok\n\n'])
      }),
    )

    const events = await collect(postSse('/echo/stream'))

    expect(posts).toBe(2)
    expect(events).toEqual([{ event: 'message', data: 'ok' }])
  })

  it('ném ApiError NETWORK_ERROR khi không kết nối được', async () => {
    server.use(http.post('/api/v1/echo/stream', () => HttpResponse.error()))

    const error = await collect(postSse('/echo/stream')).catch((e: unknown) => e)

    expect(error).toMatchObject({ status: 0, code: NETWORK_ERROR })
  })

  it('trả event: error như một event bình thường để tầng trên quyết định', async () => {
    server.use(
      http.post('/api/v1/echo/stream', () =>
        sseResponse(['event: delta\ndata: {"text":"Hel"}\n\n', 'event: error\ndata: {"code":"AI_UNAVAILABLE"}\n\n']),
      ),
    )

    const events = await collect(postSse('/echo/stream'))

    expect(events.at(-1)).toEqual({ event: 'error', data: '{"code":"AI_UNAVAILABLE"}' })
  })

  it('hủy bằng AbortSignal giữa chừng ném AbortError và dừng đọc', async () => {
    server.use(
      http.post('/api/v1/echo/stream', () =>
        sseResponse(['data: 1\n\n', 'data: 2\n\n', 'data: 3\n\n'], { delayMs: 30 }),
      ),
    )
    const controller = new AbortController()
    const received: string[] = []

    const run = (async () => {
      for await (const event of postSse('/echo/stream', { signal: controller.signal })) {
        received.push(event.data)
        controller.abort()
      }
    })()

    await expect(run).rejects.toMatchObject({ name: 'AbortError' })
    expect(received).toEqual(['1'])
  })

  it('hủy trước khi gửi ném AbortError chứ không phải ApiError', async () => {
    server.use(http.post('/api/v1/echo/stream', () => sseResponse(['data: x\n\n'])))
    const controller = new AbortController()
    controller.abort()

    await expect(collect(postSse('/echo/stream', { signal: controller.signal }))).rejects.toMatchObject({
      name: 'AbortError',
    })
  })
})
