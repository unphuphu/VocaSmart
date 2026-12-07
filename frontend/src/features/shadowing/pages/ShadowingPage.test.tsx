import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { PRIVACY_NOTICE_KEY } from '@/features/shadowing/privacy'
import { ME, problem, signedInHandlers } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'
import { lesson, sentence, shadowingEnabledMe, shadowingHandlers } from '@/test/shadowingHandlers'
import { FakeAudio, FakeRecognition, FakeUtterance, fakeSpeechSynthesis } from '@/test/speechFakes'

const standUp = lesson('OFFICE', 'Daily Stand-up Meeting', [
  sentence(1, 'Good morning, everyone.', 'Chào buổi sáng mọi người.', 4000, '/audio/shadowing/office-1/01.mp3'),
  sentence(2, 'Let us keep it short.', 'Mình họp nhanh nhé.', 4000, '/audio/shadowing/office-1/02.mp3'),
])
const deadline = lesson(
  'OFFICE',
  'Asking for a Deadline Extension',
  [sentence(1, 'Do you have a few minutes?', 'Anh có rảnh vài phút không?', 3000)],
  {
    id: 'a1b2c3d4-0000-4000-8000-000000000001',
    lessonId: '',
    pronunciationScore: 88,
    speedScore: 73,
    totalScore: 82,
    sentencesPracticed: 2,
    createdAt: '2026-12-07T02:15:30Z',
  },
)
const pitch = lesson('OFFICE', 'Project Update', [sentence(1, 'Thank you all for joining.', 'Cảm ơn mọi người.', 60000)])
const hometown = lesson('IELTS', 'Describe Your Hometown', [
  sentence(1, 'I come from a small coastal town.', 'Tôi đến từ một thị trấn nhỏ ven biển.', 3000),
])
const ALL = [standUp, deadline, pitch, hometown]

let clock = 0

function setup(lessons = ALL, { streak = ME.streak } = {}) {
  const api = shadowingHandlers(lessons)
  server.use(shadowingEnabledMe(streak), ...signedInHandlers(), ...api.handlers)
  return api
}

function enableRecognition() {
  vi.stubGlobal('webkitSpeechRecognition', FakeRecognition)
}

function stubSynthesis() {
  const synth = fakeSpeechSynthesis([{ lang: 'en-US', name: 'Google US English' }])
  vi.stubGlobal('speechSynthesis', synth)
  vi.stubGlobal('SpeechSynthesisUtterance', FakeUtterance)
  return synth
}

/** Người học nói `transcript` trong `ms` mili giây rồi dừng. */
function speak(transcript: string, ms: number) {
  const recognition = FakeRecognition.last()!
  act(() => {
    recognition.onaudiostart?.()
    recognition.onspeechstart?.()
    clock += ms
    recognition.onresult?.({ resultIndex: 0, results: [Object.assign([{ transcript }], { isFinal: true })] })
    recognition.onspeechend?.()
    recognition.onend?.()
  })
}

const sentenceButton = (text: string) => screen.getByRole('button', { name: new RegExp(text) })
const recordButton = () => screen.getByRole('button', { name: /^(Ghi âm nhại lại|Dừng ghi âm) câu/ })

beforeEach(() => {
  FakeAudio.reset()
  FakeRecognition.reset()
  vi.stubGlobal('Audio', FakeAudio)
  clock = 0
  vi.spyOn(performance, 'now').mockImplementation(() => clock)
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('ShadowingPage', () => {
  it('cờ tắt ⇒ giữ "Sắp ra mắt", không gọi API Shadowing', async () => {
    const api = shadowingHandlers(ALL)
    server.use(...signedInHandlers(), ...api.handlers)
    renderApp('/shadowing')

    expect(await screen.findByRole('heading', { level: 2, name: 'Sắp ra mắt' })).toBeInTheDocument()
    expect(api.calls.list).toBe(0)
  })

  it('mặc định chủ đề công sở, bài đầu tiên, bản chép lời có nghĩa, Bài luyện khác có thời lượng thật', async () => {
    setup()
    renderApp('/shadowing')

    expect(await screen.findByRole('heading', { level: 2, name: standUp.title })).toBeInTheDocument()
    const topics = screen.getByRole('group', { name: 'Chủ đề Shadowing' })
    expect(within(topics).getByRole('button', { name: /Giao tiếp công sở/ })).toHaveAttribute('aria-pressed', 'true')
    expect(within(topics).getByRole('button', { name: 'IELTS Speaking' })).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByText('Giọng Mỹ • Tốc độ chuẩn • 2 câu')).toBeInTheDocument()
    expect(screen.getByText('00:00 / 00:08')).toBeInTheDocument()
    expect(screen.getByText('"Good morning, everyone."')).toHaveAttribute('lang', 'en')
    expect(screen.getByText('Chào buổi sáng mọi người.')).toBeInTheDocument()

    const others = screen.getByRole('article', { name: 'Bài luyện khác' })
    expect(within(others).getByText('3 bài')).toBeInTheDocument()
    expect(within(others).getAllByRole('link').map((link) => link.textContent)).toEqual([
      'Daily Stand-up MeetingĐang luyện00:08',
      'Asking for a Deadline ExtensionLần gần nhất 82%00:03',
      'Project Update01:00',
    ])
    expect(within(others).getByRole('link', { name: /Daily Stand-up/ })).toHaveAttribute('aria-current', 'page')
    // Stitch có ô Ngữ điệu; PRD và kiến trúc 9.8 #4 bỏ.
    expect(screen.queryByText('Ngữ điệu')).not.toBeInTheDocument()
  })

  it('đổi chủ đề và chọn bài khác cập nhật ?topic=&lesson=', async () => {
    setup()
    const { router } = renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'IELTS Speaking' }))
    expect(await screen.findByRole('heading', { level: 2, name: hometown.title })).toBeInTheDocument()
    expect(currentUrl(router)).toBe('/shadowing?topic=ielts')

    await user.click(screen.getByRole('button', { name: 'Giao tiếp công sở' }))
    await user.click(await screen.findByRole('link', { name: /Project Update/ }))
    expect(await screen.findByRole('heading', { level: 2, name: pitch.title })).toBeInTheDocument()
    expect(currentUrl(router)).toBe(`/shadowing?topic=office&lesson=${pitch.id}`)
  })

  it('phát mp3 từng câu đúng tốc độ, tự sang câu sau và làm nổi câu đang phát', async () => {
    setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: '1.25x' }))
    expect(screen.getByRole('button', { name: '1.25x' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByText('Giọng Mỹ • Tốc độ nhanh • 2 câu')).toBeInTheDocument()
    expect(screen.getByText('00:00 / 00:06')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Phát bài' }))
    const first = FakeAudio.last()!
    expect(first).toMatchObject({ src: standUp.sentences[0]!.audioUrl, playbackRate: 1.25, preservesPitch: true })
    expect(sentenceButton('Good morning')).toHaveAttribute('aria-current', 'true')
    expect(sentenceButton('Good morning')).toHaveTextContent('Đang phát')
    expect(screen.getByRole('button', { name: 'Tạm dừng' })).toBeInTheDocument()

    // Đổi tốc độ khi đang phát áp dụng ngay cho mp3.
    await user.click(screen.getByRole('button', { name: '0.75x' }))
    expect(first.playbackRate).toBe(0.75)

    act(() => first.finish())
    await waitFor(() => expect(FakeAudio.instances).toHaveLength(2))
    expect(FakeAudio.last()).toMatchObject({ src: standUp.sentences[1]!.audioUrl, playbackRate: 0.75 })
    expect(sentenceButton('Let us keep')).toHaveAttribute('aria-current', 'true')
    expect(sentenceButton('Good morning')).not.toHaveAttribute('aria-current')

    act(() => FakeAudio.last()!.finish())
    expect(await screen.findByRole('button', { name: 'Phát bài' })).toBeInTheDocument()
    expect(screen.getByText('00:11 / 00:11')).toBeInTheDocument()
  })

  it('mp3 lỗi ⇒ tự đọc bằng giọng trình duyệt và báo cho người học', async () => {
    setup()
    FakeAudio.failLoading = true
    const synth = stubSynthesis()
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: /Let us keep/ }))
    expect(await screen.findByText(/Không tải được âm thanh mẫu/)).toBeInTheDocument()
    expect(synth.spoken[0]).toMatchObject({ text: 'Let us keep it short.', lang: 'en-US', rate: 1 })
  })

  it('ẩn và hiện nghĩa tiếng Việt', async () => {
    setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ẩn nghĩa tiếng Việt' }))
    expect(screen.queryByText('Chào buổi sáng mọi người.')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Hiện nghĩa tiếng Việt' }))
    expect(screen.getByText('Chào buổi sáng mọi người.')).toBeInTheDocument()
  })

  it('trình duyệt không hỗ trợ nhận dạng ⇒ báo rõ, nút ghi âm tắt, vẫn nghe được', async () => {
    setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    const record = await screen.findByRole('button', { name: 'Ghi âm nhại lại câu 1' })
    expect(record).toBeDisabled()
    expect(record).toHaveAccessibleDescription(/chưa hỗ trợ ghi âm và chấm điểm\. Hãy dùng Chrome hoặc Edge/)

    await user.click(screen.getByRole('button', { name: 'Phát bài' }))
    expect(FakeAudio.instances).toHaveLength(1)
  })

  it('hiện thông báo quyền riêng tư trước lần ghi âm đầu, rồi chấm điểm câu', async () => {
    enableRecognition()
    setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ghi âm nhại lại câu 1' }))
    const dialog = await screen.findByRole('dialog', { name: 'Trước khi ghi âm' })
    expect(dialog).toHaveTextContent('nhận dạng giọng nói của trình duyệt (Google hoặc Microsoft)')
    expect(dialog).toHaveTextContent('Voca Smart không lưu bản ghi âm')
    expect(FakeRecognition.instances).toHaveLength(0)

    await user.click(within(dialog).getByRole('button', { name: 'Đã hiểu, ghi âm' }))
    expect(localStorage.getItem(PRIVACY_NOTICE_KEY)).toBe('1')
    expect(FakeRecognition.instances).toHaveLength(1)
    expect(FakeRecognition.last()!.lang).toBe('en-US')
    expect(await screen.findByText('Đang ghi âm...')).toBeInTheDocument()
    expect(recordButton()).toHaveAccessibleName('Dừng ghi âm câu 1')

    // Câu 1 gồm 3 từ, 4000 ms: nói đủ 3 từ trong 4200 ms.
    speak('good morning everyone', 4200)

    const score = screen.getByRole('article', { name: 'Đánh giá phát âm' })
    const terms = await within(score).findAllByRole('term')
    const values = Object.fromEntries(terms.map((term) => [term.textContent, term.nextElementSibling?.textContent]))
    expect(values).toEqual({ 'Phát âm': '100%', 'Tốc độ': '100%', Tổng: '100%' })
    expect(within(score).getByText('"good morning everyone"')).toBeInTheDocument()
    expect(within(score).getByText('Đã luyện 1/2 câu')).toBeInTheDocument()
    expect(sentenceButton('Good morning')).toHaveTextContent('Tổng 100%')
    expect(screen.getByText('Điểm câu 1: Phát âm 100%, Tốc độ 100%, Tổng 100%.')).toBeInTheDocument()

    // Lần sau không hỏi lại.
    await user.click(recordButton())
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(FakeRecognition.instances).toHaveLength(2)
  })

  it('từ chối micro ⇒ báo rõ bằng tiếng Việt, vẫn nghe được', async () => {
    enableRecognition()
    localStorage.setItem(PRIVACY_NOTICE_KEY, '1')
    setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ghi âm nhại lại câu 1' }))
    act(() => FakeRecognition.last()!.fail('not-allowed'))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Bạn đã chặn quyền dùng micro. Hãy cho phép micro trong cài đặt trình duyệt để ghi âm; bạn vẫn nghe được bài luyện.',
    )
    await user.click(screen.getByRole('button', { name: 'Phát bài' }))
    expect(FakeAudio.instances).toHaveLength(1)
  })

  it('Hoàn thành bài gửi điểm các câu đã luyện, làm mới streak và lượt gần nhất', async () => {
    enableRecognition()
    localStorage.setItem(PRIVACY_NOTICE_KEY, '1')
    const api = setup()
    renderApp('/shadowing')
    const user = userEvent.setup()

    const complete = await screen.findByRole('button', { name: 'Hoàn thành bài' })
    expect(complete).toBeDisabled()
    expect(complete).toHaveAccessibleDescription('Luyện ít nhất một câu để lưu điểm bài.')

    // Câu 2 (5 từ, 4000 ms): nói đúng 4 từ, chậm gấp rưỡi.
    await user.click(screen.getByRole('button', { name: /Let us keep/ }))
    await user.click(recordButton())
    speak('let us keep short', 6000)
    expect(await screen.findByText('Đã luyện 1/2 câu')).toBeInTheDocument()

    // Streak trên Topbar đổi sau khi nộp (Q54).
    server.use(shadowingEnabledMe(ME.streak + 1))
    await user.click(screen.getByRole('button', { name: 'Hoàn thành bài' }))

    await waitFor(() => expect(api.requests).toHaveLength(1))
    // Phát âm 4/5 = 80; Tốc độ log2(1,5) ⇒ 52; Tổng 0,7·80 + 0,3·52 = 71,6 ⇒ 72.
    expect(api.requests[0]).toEqual({
      lessonId: standUp.id,
      body: { sentences: [{ position: 2, pronunciationScore: 80, speedScore: 52, totalScore: 72 }] },
    })
    expect(await screen.findByText('Đã lưu điểm bài luyện.')).toBeInTheDocument()
    expect(await screen.findByText(`${ME.streak + 1} ngày`)).toBeInTheDocument()
    expect(await screen.findByText('Phát âm 80% • Tốc độ 52% • Tổng 72% (1 câu)')).toBeInTheDocument()
    expect(screen.getByText('Đã luyện 0/2 câu')).toBeInTheDocument()
    const others = screen.getByRole('article', { name: 'Bài luyện khác' })
    expect(await within(others).findByText('Đang luyện • Lần gần nhất 72%')).toBeInTheDocument()
  })

  it('nộp lỗi ⇒ báo lỗi, giữ điểm để thử lại', async () => {
    enableRecognition()
    localStorage.setItem(PRIVACY_NOTICE_KEY, '1')
    setup()
    server.use(http.post('/api/v1/shadowing/lessons/:id/attempts', () => problem(500, 'INTERNAL_ERROR')))
    renderApp('/shadowing')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Ghi âm nhại lại câu 1' }))
    speak('good morning everyone', 4000)
    await user.click(screen.getByRole('button', { name: 'Hoàn thành bài' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra, vui lòng thử lại.')
    expect(screen.getByText('Đã luyện 1/2 câu')).toBeInTheDocument()
  })

  it('chủ đề chưa có bài ⇒ trạng thái trống', async () => {
    setup([standUp])
    renderApp('/shadowing?topic=daily')

    expect(await screen.findByRole('heading', { name: 'Chủ đề này chưa có bài luyện' })).toBeInTheDocument()
  })

  it('lỗi tải danh sách ⇒ báo lỗi và thử lại được', async () => {
    const api = setup()
    let fail = true
    server.use(
      http.get('/api/v1/shadowing/lessons', () => (fail ? problem(500, 'INTERNAL_ERROR') : undefined)),
      ...api.handlers,
    )
    renderApp('/shadowing')

    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra')
    fail = false
    await userEvent.setup().click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('heading', { level: 2, name: standUp.title })).toBeInTheDocument()
  })

  it('lỗi tải bài ⇒ báo lỗi, vẫn chọn được bài khác', async () => {
    setup()
    server.use(http.get(`/api/v1/shadowing/lessons/${standUp.id}`, () => problem(404, 'NOT_FOUND')))
    renderApp('/shadowing')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tìm thấy nội dung này.')
    expect(screen.getByRole('link', { name: /Project Update/ })).toBeInTheDocument()
  })

  it('đang tải ⇒ có trạng thái chờ', async () => {
    setup()
    renderApp('/shadowing')
    expect(await screen.findByText('Đang tải bài luyện…')).toBeInTheDocument()
    expect(await screen.findByRole('region', { name: standUp.title })).toBeInTheDocument()
    expect(screen.queryByText('Đang tải bài luyện…')).not.toBeInTheDocument()
  })
})
