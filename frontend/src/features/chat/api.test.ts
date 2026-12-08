import { describe, expect, it } from 'vitest'

import { toChatEvent, type ChatStreamEvent } from '@/features/chat/api'
import { parseSseStream } from '@/lib/api/sse'

/** Luồng thật ghi lại bằng `curl -N` từ backend dev (provider `fake`, Task 52): không có dấu cách sau `:`. */
const REAL_STREAM =
  'event:ready\ndata:{}\n\n' +
  'event:delta\ndata:{"text":"That sounds great! "}\n\n' +
  'event:delta\ndata:{"text":"What do you usually do "}\n\n' +
  'event:delta\ndata:{"text":"on weekends?"}\n\n' +
  'event:suggestions\ndata:{"suggestions":[{"en":"I like reading books.","vi":"Tôi thích đọc sách."},{"en":"I often go hiking.","vi":"Tôi hay đi leo núi."}]}\n\n' +
  'event:done\ndata:{"remainingToday":98}\n\n'

function streamOf(text: string, chunkSize: number): ReadableStream<Uint8Array> {
  const bytes = new TextEncoder().encode(text)
  return new ReadableStream({
    start(controller) {
      for (let i = 0; i < bytes.length; i += chunkSize) controller.enqueue(bytes.slice(i, i + chunkSize))
      controller.close()
    },
  })
}

async function readEvents(text: string, chunkSize: number): Promise<ChatStreamEvent[]> {
  const events: ChatStreamEvent[] = []
  for await (const raw of parseSseStream(streamOf(text, chunkSize))) {
    const event = toChatEvent(raw.event, raw.data)
    if (event) events.push(event)
  }
  return events
}

describe('toChatEvent với luồng thật của backend', () => {
  const expected: ChatStreamEvent[] = [
    { type: 'ready' },
    { type: 'delta', text: 'That sounds great! ' },
    { type: 'delta', text: 'What do you usually do ' },
    { type: 'delta', text: 'on weekends?' },
    {
      type: 'suggestions',
      suggestions: [
        { en: 'I like reading books.', vi: 'Tôi thích đọc sách.' },
        { en: 'I often go hiking.', vi: 'Tôi hay đi leo núi.' },
      ],
    },
    { type: 'done', remainingToday: 98 },
  ]

  it('đọc đủ sáu sự kiện theo thứ tự', async () => {
    expect(await readEvents(REAL_STREAM, 4096)).toEqual(expected)
  })

  it('vẫn đúng khi chunk bị cắt ở từng byte (kể cả giữa ký tự tiếng Việt)', async () => {
    expect(await readEvents(REAL_STREAM, 1)).toEqual(expected)
  })

  it('event error có mã', () => {
    expect(toChatEvent('error', '{"code":"AI_UNAVAILABLE","message":"x"}')).toEqual({
      type: 'error',
      code: 'AI_UNAVAILABLE',
    })
  })

  it('event correction có câu sửa và giải thích; thiếu câu sửa thì bỏ qua', () => {
    expect(
      toChatEvent('correction', '{"correction":{"corrected":"I went home.","explanation":"Dùng quá khứ."}}'),
    ).toEqual({ type: 'correction', correction: { corrected: 'I went home.', explanation: 'Dùng quá khứ.' } })
    expect(toChatEvent('correction', '{"correction":{"corrected":"I went home."}}')).toEqual({
      type: 'correction',
      correction: { corrected: 'I went home.', explanation: '' },
    })
    expect(toChatEvent('correction', '{"correction":null}')).toBeNull()
    expect(toChatEvent('correction', '{"correction":{"corrected":"  "}}')).toBeNull()
    expect(toChatEvent('correction', 'hỏng')).toBeNull()
  })
})
