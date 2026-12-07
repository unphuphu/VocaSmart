import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { chatEnabledMe, chatHandlers, conversation, TOPICS } from '@/test/chatHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const PRIVACY =
  'Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân.'

function setup(options: Parameters<typeof chatHandlers>[0] = {}) {
  const api = chatHandlers(options)
  server.use(chatEnabledMe(), ...signedInHandlers(), ...api.handlers)
  return api
}

const topicBox = () => screen.findByRole('textbox', { name: 'Chủ đề hội thoại' })

describe('ChatStartPage', () => {
  it('hiện lời mời, 3 chủ đề gợi ý, thông báo quyền riêng tư và trạng thái trống của lịch sử', async () => {
    setup()
    renderApp('/chat')

    expect(await topicBox()).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Chat AI' })).toBeInTheDocument()
    expect(screen.getByText('Hãy yêu cầu một chủ đề hội thoại.')).toBeVisible()
    expect(screen.getByText(PRIVACY)).toBeVisible()
    expect(await screen.findByText(TOPICS[0]!.vi)).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: /^Bắt đầu hội thoại về chủ đề / })).toHaveLength(3)
    expect(await screen.findByText('Chưa có hội thoại nào')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Bắt đầu' })).toBeDisabled()
  })

  it('nhập chủ đề rồi Bắt đầu: gọi POST /conversations với topicInput và chuyển sang /chat/:id', async () => {
    const created = conversation({ id: 'c-new', topicEn: 'Travel' })
    const api = setup({ created })
    const { router } = renderApp('/chat')
    const user = userEvent.setup()

    await user.type(await topicBox(), '  Du lịch sân bay  ')
    await user.click(screen.getByRole('button', { name: 'Bắt đầu' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/chat/c-new'))
    expect(api.created).toEqual(['Du lịch sân bay'])
    expect(await screen.findByText('Hi! What can I get for you today?')).toBeInTheDocument()
  })

  it('chặn chủ đề quá 100 ký tự', async () => {
    setup()
    renderApp('/chat')
    const user = userEvent.setup()
    const box = await topicBox()

    await user.click(box)
    await user.paste('a'.repeat(150))

    expect(box).toHaveValue('a'.repeat(100))
  })

  it('bấm một chủ đề gợi ý thì bắt đầu hội thoại ngay với chủ đề tiếng Anh đó', async () => {
    const created = conversation({ id: 'c-topic' })
    const api = setup({ created })
    const { router } = renderApp('/chat')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: `Bắt đầu hội thoại về chủ đề ${TOPICS[1]!.en}` }))

    await waitFor(() => expect(currentUrl(router)).toBe('/chat/c-topic'))
    expect(api.created).toEqual([TOPICS[1]!.en])
  })

  it('tạo hội thoại lỗi: báo đúng câu, giữ chủ đề đã nhập và ở lại trang', async () => {
    const api = setup({ failCreateWith: { status: 503, code: 'AI_CAPACITY_EXHAUSTED' } })
    const { router } = renderApp('/chat')
    const user = userEvent.setup()

    await user.type(await topicBox(), 'Airport')
    await user.click(screen.getByRole('button', { name: 'Bắt đầu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Tạm hết lượt, quay lại sau')
    expect(await topicBox()).toHaveValue('Airport')
    expect(currentUrl(router)).toBe('/chat')
    expect(api.created).toEqual(['Airport'])
  })

  it('hết lượt trong ngày khi tạo hội thoại: hiện câu "quay lại vào ngày mai"', async () => {
    setup({ failCreateWith: { status: 429, code: 'AI_QUOTA_EXCEEDED' } })
    renderApp('/chat')
    const user = userEvent.setup()

    await user.type(await topicBox(), 'Airport')
    await user.click(screen.getByRole('button', { name: 'Bắt đầu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai')
  })

  it('không tải được chủ đề gợi ý vẫn cho tự nhập chủ đề', async () => {
    setup()
    server.use(http.get('/api/v1/chat/suggested-topics', () => HttpResponse.json({}, { status: 502 })))
    renderApp('/chat')

    expect(await screen.findByText(/Chưa tải được chủ đề gợi ý/)).toBeInTheDocument()
    expect(await topicBox()).toBeEnabled()
  })

  it('lịch sử: liệt kê hội thoại, mở được hội thoại bằng liên kết', async () => {
    const first = conversation({ id: 'c1', topicEn: 'Ordering coffee', characterName: 'Barista' })
    const second = conversation({ id: 'c2', topicEn: 'Job interview', characterName: 'Nhà tuyển dụng' })
    setup({ conversations: [first, second] })
    const { router } = renderApp('/chat')
    const user = userEvent.setup()

    const link = await screen.findByRole('link', { name: 'Mở hội thoại Ordering coffee' })
    expect(link).toHaveTextContent('Barista • 1 tin nhắn')
    expect(screen.getByRole('link', { name: 'Mở hội thoại Job interview' })).toBeInTheDocument()

    await user.click(link)
    await waitFor(() => expect(currentUrl(router)).toBe('/chat/c1'))
  })

  it('xóa hội thoại: có hộp thoại xác nhận, Hủy không xóa, Xác nhận xóa rồi danh sách cập nhật', async () => {
    const first = conversation({ id: 'c1', topicEn: 'Ordering coffee' })
    const second = conversation({ id: 'c2', topicEn: 'Job interview' })
    const api = setup({ conversations: [first, second] })
    renderApp('/chat')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa hội thoại Ordering coffee' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa hội thoại này?' })
    expect(dialog).toHaveTextContent('Ordering coffee')
    await user.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(api.deleted).toEqual([])

    await user.click(screen.getByRole('button', { name: 'Xóa hội thoại Ordering coffee' }))
    await user.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Xóa hội thoại' }))

    await waitFor(() => expect(screen.queryByRole('link', { name: 'Mở hội thoại Ordering coffee' })).not.toBeInTheDocument())
    expect(api.deleted).toEqual(['c1'])
    expect(screen.getByRole('link', { name: 'Mở hội thoại Job interview' })).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })

  it('xóa lỗi: giữ hộp thoại và báo lỗi', async () => {
    const first = conversation({ id: 'c1', topicEn: 'Ordering coffee' })
    setup({ conversations: [first] })
    server.use(http.delete('/api/v1/conversations/c1', () => HttpResponse.json({ code: 'NOT_FOUND' }, { status: 500 })))
    renderApp('/chat')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa hội thoại Ordering coffee' }))
    await user.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Xóa hội thoại' }))

    expect(await within(screen.getByRole('dialog')).findByRole('alert')).toHaveTextContent('Không xóa được hội thoại')
    expect(screen.getByRole('link', { name: 'Mở hội thoại Ordering coffee', hidden: true })).toBeInTheDocument()
  })

  it('lịch sử lỗi tải: hiện lỗi và nút Thử lại', async () => {
    setup()
    server.use(http.get('/api/v1/conversations', () => HttpResponse.json({}, { status: 500 })))
    renderApp('/chat')

    const alert = await screen.findByRole('alert')
    expect(within(alert).getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
  })

  it('phân trang lịch sử khi có nhiều hơn 20 hội thoại', async () => {
    const many = Array.from({ length: 25 }, (_, index) => conversation({ id: `c${index}`, topicEn: `Topic ${index}` }))
    const api = setup({ conversations: many })
    renderApp('/chat')
    const user = userEvent.setup()

    expect(await screen.findByRole('link', { name: 'Mở hội thoại Topic 0' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Mở hội thoại Topic 24' })).not.toBeInTheDocument()

    await user.click(within(screen.getByRole('navigation', { name: 'Phân trang lịch sử hội thoại' })).getByRole('button', { name: 'Sau' }))

    expect(await screen.findByRole('link', { name: 'Mở hội thoại Topic 24' })).toBeInTheDocument()
    expect(api.pages).toContain(1)
  })

  it('xóa hội thoại duy nhất của trang cuối thì lùi về trang trước', async () => {
    const many = Array.from({ length: 21 }, (_, index) => conversation({ id: `c${index}`, topicEn: `Topic ${index}` }))
    const api = setup({ conversations: many })
    renderApp('/chat')
    const user = userEvent.setup()

    await screen.findByRole('link', { name: 'Mở hội thoại Topic 0' })
    await user.click(
      within(screen.getByRole('navigation', { name: 'Phân trang lịch sử hội thoại' })).getByRole('button', { name: 'Sau' }),
    )
    await user.click(await screen.findByRole('button', { name: 'Xóa hội thoại Topic 20' }))
    await user.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Xóa hội thoại' }))

    expect(await screen.findByRole('link', { name: 'Mở hội thoại Topic 0' })).toBeInTheDocument()
    expect(api.deleted).toEqual(['c20'])
  })

  it('cờ chat tắt: vẫn hiện "Sắp ra mắt" thay cho màn hình', async () => {
    server.use(...signedInHandlers())
    renderApp('/chat')

    expect(await screen.findByRole('heading', { level: 1, name: 'Chat AI' })).toBeInTheDocument()
    expect(within(screen.getByRole('main')).getByText('Sắp ra mắt')).toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: 'Chủ đề hội thoại' })).not.toBeInTheDocument()
  })
})
