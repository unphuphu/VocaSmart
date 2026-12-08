import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { problem, signedInHandlers } from '@/test/authHandlers'
import {
  chatEnabledMe,
  chatHandlers,
  controlledSse,
  conversation,
  message,
  REPLY_SUGGESTIONS,
  sseEvent,
  sseResponse,
} from '@/test/chatHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const PRIVACY =
  'Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân.'

function setup(options: Parameters<typeof chatHandlers>[0] = {}) {
  const api = chatHandlers(options)
  server.use(chatEnabledMe(), ...signedInHandlers(), ...api.handlers)
  return api
}

const input = () => screen.findByRole('textbox', { name: 'Tin nhắn tiếng Anh của bạn' })
const sendButton = () => screen.getByRole('button', { name: 'Gửi' })

async function typeAndSend(user: ReturnType<typeof userEvent.setup>, text: string) {
  await user.type(await input(), text)
  await user.click(sendButton())
}

describe('ChatConversationPage', () => {
  it('hiện nhân vật, chủ đề, lời chào, gợi ý kèm nghĩa tiếng Việt và thông báo quyền riêng tư', async () => {
    setup({ conversations: [conversation({ id: 'c1' })] })
    renderApp('/chat/c1')

    expect(await screen.findByText('Hi! What can I get for you today?')).toBeInTheDocument()
    expect(screen.getByText('Nhân vật: Barista tại quán cà phê • Chủ đề: Ordering coffee at a cafe')).toBeInTheDocument()
    expect(screen.getByText(PRIVACY)).toBeVisible()
    expect(screen.getByRole('button', { name: `Điền câu gợi ý vào khung chat: ${REPLY_SUGGESTIONS[0]!.en} ${REPLY_SUGGESTIONS[0]!.vi}` })).toHaveTextContent(
      REPLY_SUGGESTIONS[0]!.vi,
    )
    expect(screen.getAllByRole('button', { name: /^Điền câu gợi ý/ })).toHaveLength(3)
    // Vùng tin mới cho trình đọc màn hình.
    const log = screen.getByRole('log')
    expect(log).toHaveAttribute('aria-live', 'polite')
    expect(within(log).getByText('Hi! What can I get for you today?')).toBeInTheDocument()
    expect(sendButton()).toBeDisabled()
  })

  it('không có hội thoại thì báo lỗi và có đường quay lại', async () => {
    setup()
    renderApp('/chat/khong-co')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tìm thấy nội dung này.')
    expect(screen.getByRole('link', { name: 'Quay lại Chat AI' })).toHaveAttribute('href', '/chat')
  })

  it('hiển thị trạng thái đang tải trước khi có dữ liệu', async () => {
    const detail = conversation({ id: 'c1' })
    setup({ conversations: [detail] })
    let release!: () => void
    const gate = new Promise<void>((resolve) => {
      release = resolve
    })
    server.use(
      http.get('/api/v1/conversations/c1', async () => {
        await gate
        return HttpResponse.json(detail)
      }),
    )
    renderApp('/chat/c1')

    expect(await screen.findByText('Đang tải hội thoại…')).toBeInTheDocument()
    release()
    expect(await screen.findByText('Hi! What can I get for you today?')).toBeInTheDocument()
  })

  it('gợi ý chỉ điền vào ô chat, không tự gửi; người dùng bấm Gửi mới gửi', async () => {
    const api = setup({ conversations: [conversation({ id: 'c1' })] })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await user.click(
      await screen.findByRole('button', { name: `Điền câu gợi ý vào khung chat: ${REPLY_SUGGESTIONS[1]!.en} ${REPLY_SUGGESTIONS[1]!.vi}` }),
    )

    expect(await input()).toHaveValue(REPLY_SUGGESTIONS[1]!.en)
    expect(await input()).toHaveFocus()
    expect(api.sent).toEqual([])

    await user.click(sendButton())
    await waitFor(() => expect(api.sent).toEqual([{ conversationId: 'c1', content: REPLY_SUGGESTIONS[1]!.en }]))
  })

  it('nút Gợi ý thu gọn và mở lại bảng gợi ý', async () => {
    setup({ conversations: [conversation({ id: 'c1' })] })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    const toggle = await screen.findByRole('button', { name: 'Gợi ý' })
    expect(toggle).toHaveAttribute('aria-expanded', 'true')
    await user.click(toggle)
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('button', { name: /^Điền câu gợi ý/ })).not.toBeInTheDocument()
    await user.click(toggle)
    expect(screen.getAllByRole('button', { name: /^Điền câu gợi ý/ })).toHaveLength(3)
  })

  it('gửi tin: hiện tin của bạn ngay, chữ của AI hiện dần, rồi lưu, xóa ô nhập, cập nhật gợi ý và số lượt', async () => {
    const stream = controlledSse()
    const api = setup({
      conversations: [conversation({ id: 'c1' })],
      send: ({ conversationId, content }) => {
        // Backend thật lưu khi hoàn tất; ở đây lưu trước vì FE chỉ tải lại sau `done`.
        api.persist(conversationId, content, 'Sure! Here you go.', [
          { en: 'Thanks a lot!', vi: 'Cảm ơn nhiều!' },
        ])
        return stream.response()
      },
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'One latte, please.')

    // Tin của người dùng hiện ngay, ô nhập giữ nội dung và chỉ đọc trong lúc chờ.
    expect(await screen.findByText('One latte, please.', { selector: 'div' })).toBeInTheDocument()
    expect(await input()).toHaveValue('One latte, please.')
    expect(await input()).toHaveAttribute('readonly')
    expect(screen.getByRole('button', { name: 'Đang gửi…' })).toBeDisabled()
    expect(screen.getByText('Trợ lý đang trả lời…')).toBeInTheDocument()
    expect(api.sent).toEqual([{ conversationId: 'c1', content: 'One latte, please.' }])

    await act(async () => {
      stream.push(sseEvent('ready'))
      stream.push(sseEvent('delta', { text: 'Sure! ' }))
    })
    expect(await screen.findByText(/Sure!/)).toBeInTheDocument()
    expect(screen.queryByText('Sure! Here you go.')).not.toBeInTheDocument()

    await act(async () => {
      stream.push(sseEvent('delta', { text: 'Here you go.' }))
    })
    expect(await screen.findByText('Sure! Here you go.')).toBeInTheDocument()
    // Đang stream: chưa có gợi ý mới, vùng log chưa chứa tin dở.
    expect(within(screen.getByRole('log')).queryByText('Sure! Here you go.')).not.toBeInTheDocument()

    await act(async () => {
      stream.push(sseEvent('suggestions', { suggestions: [{ en: 'Thanks a lot!', vi: 'Cảm ơn nhiều!' }] }))
      stream.push(sseEvent('done', { remainingToday: 97 }))
      stream.close()
    })

    expect(await screen.findByText('Hôm nay còn 97 lượt chat')).toBeInTheDocument()
    await waitFor(() => expect(within(screen.getByRole('log')).getByText('Sure! Here you go.')).toBeInTheDocument())
    expect(within(screen.getByRole('log')).getByText('One latte, please.')).toBeInTheDocument()
    expect(await input()).toHaveValue('')
    expect(await input()).not.toHaveAttribute('readonly')
    expect(await screen.findByRole('button', { name: 'Điền câu gợi ý vào khung chat: Thanks a lot! Cảm ơn nhiều!' })).toBeInTheDocument()
    expect(screen.queryByText('Trợ lý đang trả lời…')).not.toBeInTheDocument()
    // Không còn bản sao tạm của tin người dùng ngoài vùng log.
    expect(screen.getAllByText('One latte, please.', { selector: 'div' })).toHaveLength(1)
  })

  it('câu có lỗi: hiện ô Sửa lỗi câu dưới tin của bạn khi đang stream và sau khi lưu', async () => {
    const stream = controlledSse()
    const correction = { corrected: 'I went to the park yesterday.', explanation: 'Quá khứ của go là went.' }
    const api = setup({
      conversations: [conversation({ id: 'c1' })],
      send: ({ conversationId, content }) => {
        api.persist(conversationId, content, 'Nice! Which park?', REPLY_SUGGESTIONS, correction)
        return stream.response()
      },
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'I goed to the park yesterday.')
    await act(async () => {
      stream.push(sseEvent('ready'))
      stream.push(sseEvent('delta', { text: 'Nice! Which park?' }))
    })
    expect(screen.queryByTestId('chat-correction')).not.toBeInTheDocument()

    await act(async () => {
      stream.push(sseEvent('correction', { correction }))
    })
    const pending = await screen.findByTestId('chat-correction')
    expect(pending).toHaveTextContent('Sửa lỗi câu')
    expect(pending).toHaveTextContent('I went to the park yesterday.')
    expect(pending).toHaveTextContent('Quá khứ của go là went.')

    await act(async () => {
      stream.push(sseEvent('suggestions', { suggestions: REPLY_SUGGESTIONS }))
      stream.push(sseEvent('done', { remainingToday: 97 }))
      stream.close()
    })
    await waitFor(() => expect(within(screen.getByRole('log')).getByTestId('chat-correction')).toBeInTheDocument())
    expect(screen.getAllByTestId('chat-correction')).toHaveLength(1)
  })

  it('tin đã lưu: chỉ tin của bạn có lỗi mới có ô Sửa lỗi câu, giải thích rỗng thì không hiện dòng giải thích', async () => {
    setup({
      conversations: [
        conversation({
          id: 'c1',
          messages: [
            message({ role: 'ASSISTANT', content: 'Hi! How was your weekend?' }),
            message({ role: 'USER', content: 'It were great.', correction: { corrected: 'It was great.', explanation: '' } }),
            message({ role: 'ASSISTANT', content: 'Cool! What did you do?' }),
            message({ role: 'USER', content: 'I watched a movie.', correction: null }),
          ],
        }),
      ],
    })
    renderApp('/chat/c1')

    const note = await screen.findByTestId('chat-correction')
    expect(screen.getAllByTestId('chat-correction')).toHaveLength(1)
    expect(note).toHaveTextContent('It was great.')
    expect(note.querySelectorAll('p')).toHaveLength(1)
  })

  it('Enter trong ô nhập cũng gửi tin', async () => {
    const api = setup({ conversations: [conversation({ id: 'c1' })] })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await user.type(await input(), 'Hello{Enter}')

    await waitFor(() => expect(api.sent).toEqual([{ conversationId: 'c1', content: 'Hello' }]))
    expect(await screen.findByText('Sure! You said: Hello')).toBeInTheDocument()
  })

  it('tin tối đa 500 ký tự', async () => {
    setup({ conversations: [conversation({ id: 'c1' })] })
    renderApp('/chat/c1')
    const user = userEvent.setup()
    const box = await input()

    await user.click(box)
    await user.paste('a'.repeat(600))

    expect(box).toHaveValue('a'.repeat(500))
  })

  it('lỗi AI_UNAVAILABLE trước khi mở stream: giữ nội dung, hiện Gửi lại, gửi lại thành công', async () => {
    const api = setup({
      conversations: [conversation({ id: 'c1' })],
      send: ({ attempt, conversationId, content }) => {
        if (attempt === 1) return problem(502, 'AI_UNAVAILABLE')
        api.persist(conversationId, content, 'Sure! You said: One latte.', [])
        return sseResponse([
          sseEvent('ready'),
          sseEvent('delta', { text: 'Sure! You said: One latte.' }),
          sseEvent('suggestions', { suggestions: [] }),
          sseEvent('done', {}),
        ])
      },
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'One latte.')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Dịch vụ AI đang gặp sự cố, vui lòng thử lại.')
    expect(await input()).toHaveValue('One latte.')
    expect(screen.getByText('Chưa gửi được')).toBeInTheDocument()

    await user.click(within(alert).getByRole('button', { name: 'Gửi lại' }))

    expect(await screen.findByText('Sure! You said: One latte.')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
    expect(api.sent.map((item) => item.content)).toEqual(['One latte.', 'One latte.'])
    expect(await input()).toHaveValue('')
  })

  it('hết lượt trong ngày: câu "quay lại vào ngày mai", không có Gửi lại, giữ nội dung', async () => {
    setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => problem(429, 'AI_QUOTA_EXCEEDED'),
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hello')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai')
    expect(within(alert).queryByRole('button', { name: 'Gửi lại' })).not.toBeInTheDocument()
    expect(await input()).toHaveValue('Hello')
  })

  it('mọi nhà cung cấp hết hạn mức: "Tạm hết lượt, quay lại sau", giữ nội dung', async () => {
    setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => problem(503, 'AI_CAPACITY_EXHAUSTED'),
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hello')

    expect(await screen.findByRole('alert')).toHaveTextContent('Tạm hết lượt, quay lại sau')
    expect(await input()).toHaveValue('Hello')
  })

  it('CONVERSATION_FULL: gợi ý tạo hội thoại mới và khóa ô nhập', async () => {
    setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => problem(422, 'CONVERSATION_FULL'),
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hello')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Hội thoại đã dài, hãy bắt đầu hội thoại mới')
    expect(within(alert).getByRole('link', { name: 'Hội thoại mới' })).toHaveAttribute('href', '/chat')
    expect(within(alert).queryByRole('button', { name: 'Gửi lại' })).not.toBeInTheDocument()
    expect(await input()).toBeDisabled()
  })

  it('hội thoại đã đủ 100 tin: khóa ô nhập ngay và báo bắt đầu hội thoại mới', async () => {
    const messages = Array.from({ length: 100 }, (_, index) =>
      message({ role: index % 2 === 0 ? 'ASSISTANT' : 'USER', content: `Tin ${index}` }),
    )
    setup({ conversations: [conversation({ id: 'c1', messages })] })
    renderApp('/chat/c1')

    expect(await screen.findByText('Hội thoại đã dài, hãy bắt đầu hội thoại mới')).toBeInTheDocument()
    expect(await input()).toBeDisabled()
    expect(sendButton()).toBeDisabled()
  })

  it('event: error giữa chừng: bỏ chữ dở, báo lỗi, giữ nội dung, cho Gửi lại và không lưu tin', async () => {
    const api = setup({
      conversations: [conversation({ id: 'c1' })],
      send: ({ attempt, conversationId, content }) => {
        if (attempt === 1) {
          return sseResponse([
            sseEvent('ready'),
            sseEvent('delta', { text: 'Half an answ' }),
            sseEvent('error', { code: 'AI_UNAVAILABLE', message: 'Provider failed' }),
          ])
        }
        api.persist(conversationId, content, 'Full answer.', [])
        return sseResponse([sseEvent('delta', { text: 'Full answer.' }), sseEvent('done', {})])
      },
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Tell me more')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Dịch vụ AI đang gặp sự cố, vui lòng thử lại.')
    expect(screen.queryByText(/Half an answ/)).not.toBeInTheDocument()
    expect(await input()).toHaveValue('Tell me more')
    expect(api.store.get('c1')!.messages).toHaveLength(1)

    await user.click(within(alert).getByRole('button', { name: 'Gửi lại' }))

    expect(await screen.findByText('Full answer.')).toBeInTheDocument()
    expect(api.store.get('c1')!.messages).toHaveLength(3)
  })

  it('stream đóng mà không có done: coi là lỗi mạng, bỏ chữ dở và cho Gửi lại', async () => {
    setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => sseResponse([sseEvent('ready'), sseEvent('delta', { text: 'Cut off' })]),
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hi')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Không kết nối được máy chủ')
    expect(within(alert).getByRole('button', { name: 'Gửi lại' })).toBeInTheDocument()
    expect(screen.queryByText('Cut off')).not.toBeInTheDocument()
    expect(await input()).toHaveValue('Hi')
  })

  it('không kết nối được máy chủ khi gửi: giữ nội dung và cho Gửi lại', async () => {
    setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => HttpResponse.error(),
    })
    renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hi')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Không kết nối được máy chủ')
    expect(within(alert).getByRole('button', { name: 'Gửi lại' })).toBeInTheDocument()
  })

  it('nội dung người dùng và AI chỉ hiển thị dạng văn bản thuần', async () => {
    const hostile = '<img src=x onerror=alert(1)> **đậm** <b>b</b>'
    setup({
      conversations: [
        conversation({
          id: 'c1',
          messages: [
            message({ role: 'USER', content: '<script>alert(2)</script>' }),
            message({ role: 'ASSISTANT', content: hostile, suggestions: [{ en: '<i>x</i>', vi: '<u>y</u>' }] }),
          ],
        }),
      ],
    })
    renderApp('/chat/c1')

    expect(await screen.findByText(hostile)).toBeInTheDocument()
    expect(screen.getByText('<script>alert(2)</script>')).toBeInTheDocument()
    expect(screen.getByText('<i>x</i>')).toBeInTheDocument()
    expect(document.querySelector('img, script, b, i, u')).toBeNull()
  })

  it('rời trang khi đang stream thì hủy request tới server', async () => {
    let cancelled = false
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        controller.enqueue(new TextEncoder().encode(sseEvent('ready')))
      },
      cancel() {
        cancelled = true
      },
    })
    const api = setup({
      conversations: [conversation({ id: 'c1' })],
      send: () => new HttpResponse(body, { headers: { 'Content-Type': 'text/event-stream' } }),
    })
    const { unmount } = renderApp('/chat/c1')
    const user = userEvent.setup()

    await typeAndSend(user, 'Hi')
    await screen.findByText('Trợ lý đang trả lời…')
    await waitFor(() => expect(api.sent).toHaveLength(1))
    unmount()

    await waitFor(() => expect(cancelled).toBe(true))
  })

  it('cờ chat tắt: /chat/:id vẫn hiện "Sắp ra mắt"', async () => {
    server.use(...signedInHandlers())
    renderApp('/chat/c1')

    expect(await screen.findByRole('heading', { level: 1, name: 'Chat AI' })).toBeInTheDocument()
    expect(within(screen.getByRole('main')).getByText('Sắp ra mắt')).toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: 'Tin nhắn tiếng Anh của bạn' })).not.toBeInTheDocument()
  })
})
