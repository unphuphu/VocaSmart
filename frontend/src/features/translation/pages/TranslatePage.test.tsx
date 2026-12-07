import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers } from '@/test/categoryHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'
import { FakeUtterance, fakeSpeechSynthesis } from '@/test/speechFakes'
import { SAMPLE_RESULT, translationEnabledMe, translationHandlers } from '@/test/translationHandlers'

const PRIVACY =
  'Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân.'

function setup(options: Parameters<typeof translationHandlers>[0] = {}) {
  const api = translationHandlers(options)
  const categories = categoryHandlers([category({ name: 'Công sở' })])
  server.use(translationEnabledMe(), ...signedInHandlers(), ...api.handlers, ...categories.handlers)
  return { ...api, words: categories.words }
}

const source = () => screen.findByRole('textbox', { name: 'Văn bản gốc (Tiếng Anh)' })

async function translate(user: ReturnType<typeof userEvent.setup>, text = 'We need to streamline onboarding.') {
  await user.type(await source(), text)
  await user.click(screen.getByRole('button', { name: 'Dịch ngay' }))
}

describe('TranslatePage', () => {
  beforeEach(() => {
    vi.stubGlobal('speechSynthesis', fakeSpeechSynthesis([{ lang: 'en-US', name: 'Google US English' }]))
    vi.stubGlobal('SpeechSynthesisUtterance', FakeUtterance)
  })
  afterEach(() => vi.unstubAllGlobals())

  it('hiện trạng thái trống, thông báo quyền riêng tư và chặn dịch khi chưa nhập', async () => {
    setup()
    renderApp('/translate')

    expect(await source()).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeInTheDocument()
    expect(screen.getByText(PRIVACY)).toBeVisible()
    expect(screen.getByText('Nhập văn bản bên trái và nhấn "Dịch ngay" để xem kết quả.')).toBeInTheDocument()
    expect(screen.getByText('0 / 500')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Dịch ngay' })).toBeDisabled()
    expect(screen.queryByText(/Hôm nay còn/)).not.toBeInTheDocument()
  })

  it('đếm ký tự, chặn quá 500 ký tự và xóa văn bản', async () => {
    setup()
    renderApp('/translate')
    const user = userEvent.setup()
    const box = await source()

    await user.type(box, 'hello')
    expect(screen.getByText('5 / 500')).toBeInTheDocument()

    await user.clear(box)
    await user.click(box)
    await user.paste('a'.repeat(600))
    expect(box).toHaveValue('a'.repeat(500))
    expect(screen.getByText('500 / 500')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Xóa văn bản' }))
    expect(box).toHaveValue('')
    expect(screen.getByText('0 / 500')).toBeInTheDocument()
  })

  it('dịch thành công: gửi đúng body, hiện bản dịch, từ nổi bật và số lượt còn lại', async () => {
    const api = setup()
    renderApp('/translate')
    const user = userEvent.setup()

    await translate(user)

    expect(await screen.findByText(SAMPLE_RESULT.translation)).toBeInTheDocument()
    expect(api.requests).toEqual([{ text: 'We need to streamline onboarding.', direction: 'EN_VI' }])
    expect(screen.getByText('Hôm nay còn 99 lượt dịch')).toBeInTheDocument()
    const list = screen.getByRole('list')
    expect(within(list).getAllByRole('listitem')).toHaveLength(2)
    expect(within(list).getByText('streamline')).toBeInTheDocument()
    expect(within(list).getByText(/tinh gọn/)).toBeInTheDocument()
  })

  it('đảo chiều: đổi nhãn, đưa bản dịch thành văn bản gốc và gửi VI_EN', async () => {
    const api = setup()
    renderApp('/translate')
    const user = userEvent.setup()

    await translate(user)
    await screen.findByText(SAMPLE_RESULT.translation)
    await user.click(screen.getByRole('button', { name: 'Đảo chiều ngôn ngữ' }))

    const box = await screen.findByRole('textbox', { name: 'Văn bản gốc (Tiếng Việt)' })
    expect(box).toHaveValue(SAMPLE_RESULT.translation)
    expect(screen.getByRole('heading', { level: 2, name: 'Bản dịch (Tiếng Anh)' })).toBeInTheDocument()
    expect(screen.queryByText(/Hôm nay còn/)).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Dịch ngay' }))
    await screen.findByText(/Hôm nay còn/)
    expect(api.requests.at(-1)).toMatchObject({ direction: 'VI_EN' })
    // Chiều Việt – Anh: nút nghe nằm ở khung bản dịch tiếng Anh.
    expect(screen.getAllByRole('button', { name: 'Nghe phát âm' })).toHaveLength(1)
  })

  it('nghe phát âm tiếng Anh bằng giọng trình duyệt', async () => {
    setup()
    renderApp('/translate')
    const user = userEvent.setup()
    const synth = window.speechSynthesis as unknown as ReturnType<typeof fakeSpeechSynthesis>

    expect(await screen.findByRole('button', { name: 'Nghe phát âm' })).toBeDisabled()
    await user.type(await source(), 'Hello there')
    await user.click(screen.getByRole('button', { name: 'Nghe phát âm' }))

    await waitFor(() => expect(synth.spoken.map((u) => u.text)).toEqual(['Hello there']))
  })

  it('sao chép: ghi vào clipboard, hiện "Đã sao chép" 1,5 giây qua role=status rồi trở lại', async () => {
    setup()
    const user = userEvent.setup()
    const writeText = vi.spyOn(navigator.clipboard, 'writeText').mockResolvedValue(undefined)
    renderApp('/translate')

    await translate(user)
    await screen.findByText(SAMPLE_RESULT.translation)
    await user.click(screen.getByRole('button', { name: 'Sao chép' }))

    expect(writeText).toHaveBeenCalledWith(SAMPLE_RESULT.translation)
    expect(await screen.findByRole('button', { name: 'Đã sao chép' })).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('Đã sao chép')
    await waitFor(() => expect(screen.getByRole('button', { name: 'Sao chép' })).toBeInTheDocument(), { timeout: 3000 })
    expect(screen.getByRole('status')).toBeEmptyDOMElement()
  })

  it('sao chép lỗi: báo "Không sao chép được"', async () => {
    setup()
    const user = userEvent.setup()
    vi.spyOn(navigator.clipboard, 'writeText').mockRejectedValue(new Error('denied'))
    renderApp('/translate')

    await translate(user)
    await screen.findByText(SAMPLE_RESULT.translation)
    await user.click(screen.getByRole('button', { name: 'Sao chép' }))

    expect(await screen.findByRole('button', { name: 'Không sao chép được' })).toBeInTheDocument()
  })

  it('Lưu vào danh mục: mở QuickAddWordDialog điền sẵn từ, nghĩa và lưu qua POST /words', async () => {
    const api = setup()
    renderApp('/translate')
    const user = userEvent.setup()

    await translate(user)
    await screen.findByText(SAMPLE_RESULT.translation)
    await user.click(screen.getByRole('button', { name: 'Lưu từ streamline vào danh mục' }))

    const dialog = await screen.findByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    await waitFor(() => expect(within(dialog).getByLabelText('Từ tiếng Anh')).toHaveValue('streamline'))
    expect(within(dialog).getByLabelText('Nghĩa tiếng Việt')).toHaveValue('tinh gọn')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu từ mới' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(api.words[0]).toMatchObject({ term: 'streamline', meaning: 'tinh gọn', partOfSpeech: 'VERB' })
  })

  it.each([
    [429, 'AI_QUOTA_EXCEEDED', 'Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai', false],
    [503, 'AI_CAPACITY_EXHAUSTED', 'Tạm hết lượt, quay lại sau', false],
    [503, 'AI_DISABLED', 'Tính năng AI đang tạm ngưng.', false],
    [502, 'AI_UNAVAILABLE', 'Dịch vụ AI đang gặp sự cố, vui lòng thử lại.', true],
  ])('lỗi %i %s: hiện câu đúng, giữ văn bản đã nhập', async (status, code, message, retry) => {
    setup({ failWith: { status, code } })
    renderApp('/translate')
    const user = userEvent.setup()

    await translate(user, 'Keep my text')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent(message)
    expect(within(alert).queryByRole('button', { name: 'Thử lại' }) !== null).toBe(retry)
    expect(await source()).toHaveValue('Keep my text')
    expect(screen.queryByRole('list')).not.toBeInTheDocument()
  })

  it('AI_UNAVAILABLE: Thử lại gửi lại yêu cầu', async () => {
    const api = setup({ failWith: { status: 502, code: 'AI_UNAVAILABLE' } })
    renderApp('/translate')
    const user = userEvent.setup()
    await translate(user)
    await user.click(await screen.findByRole('button', { name: 'Thử lại' }))
    await waitFor(() => expect(api.requests).toHaveLength(2))
  })

  it('hiển thị văn bản thuần, không dựng HTML từ AI', async () => {
    setup({ result: { translation: '<img src=x onerror=alert(1)> **đậm**', highlights: [], remainingToday: 5 } })
    renderApp('/translate')
    const user = userEvent.setup()
    await translate(user)

    expect(await screen.findByText('<img src=x onerror=alert(1)> **đậm**')).toBeInTheDocument()
    expect(document.querySelector('img')).toBeNull()
    expect(screen.getByText('Chưa có từ vựng nổi bật cho bản dịch này.')).toBeInTheDocument()
  })

  it('cờ translation tắt: vẫn hiện "Sắp ra mắt"', async () => {
    server.use(...signedInHandlers())
    renderApp('/translate')
    expect(await screen.findByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeInTheDocument()
    expect(within(screen.getByRole('main')).getByText('Sắp ra mắt')).toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: /Văn bản gốc/ })).not.toBeInTheDocument()
  })
})
