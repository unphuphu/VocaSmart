import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import type { GrammarTopic } from '@/features/grammar/api'
import { problem, signedInHandlers } from '@/test/authHandlers'
import { grammarHandlers, structure, tense } from '@/test/grammarHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const TENSE_NAMES: [string, string][] = [
  ['Hiện tại đơn', 'Present Simple'],
  ['Hiện tại tiếp diễn', 'Present Continuous'],
  ['Hiện tại hoàn thành', 'Present Perfect'],
  ['Hiện tại hoàn thành tiếp diễn', 'Present Perfect Continuous'],
  ['Quá khứ đơn', 'Past Simple'],
  ['Quá khứ tiếp diễn', 'Past Continuous'],
  ['Quá khứ hoàn thành', 'Past Perfect'],
  ['Quá khứ hoàn thành tiếp diễn', 'Past Perfect Continuous'],
  ['Tương lai đơn', 'Simple Future'],
  ['Tương lai tiếp diễn', 'Future Continuous'],
  ['Tương lai hoàn thành', 'Future Perfect'],
  ['Tương lai hoàn thành tiếp diễn', 'Future Perfect Continuous'],
]

const TENSES: GrammarTopic[] = TENSE_NAMES.map(([titleVi, titleEn], index) =>
  tense(index + 1, {
    titleVi,
    titleEn,
    ...(index === 0
      ? {
          formula: 'S + V(s/es) + O',
          description: 'Diễn tả thói quen, sự thật hiển nhiên.',
          exampleEn: 'She reviews new words every morning.',
          exampleVi: 'Cô ấy ôn từ mới mỗi buổi sáng.',
          status: 'LEARNED' as const,
        }
      : {}),
    ...(index === 2 ? { status: 'REVIEWING' as const } : {}),
  }),
)

const passive = structure({
  title: 'Câu bị động (Passive Voice)',
  titleVi: 'Câu bị động',
  titleEn: 'Passive Voice',
  formula: 'S + be + V3/ed (+ by O)',
  description: 'Nhấn mạnh đối tượng chịu tác động.',
})
const wish = structure({ title: 'Câu ước', formula: 'S + wish + S + V2', description: 'Điều ước trái hiện tại.' })

function setup(initial: GrammarTopic[] = [...TENSES, passive, wish]) {
  const api = grammarHandlers(initial)
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

const card = (name: string) => screen.getByRole('link', { name }).closest('article')!

describe('GrammarListPage', () => {
  it('mở sẵn tab 12 thì, số trên hai tab lấy từ dữ liệu thật, thẻ có công thức, ví dụ và huy hiệu', async () => {
    setup()
    renderApp('/grammar')

    expect(await screen.findByRole('link', { name: 'Hiện tại đơn' })).toBeInTheDocument()
    const tenses = screen.getByRole('tab', { name: 'Các thì tiếng Anh (12)' })
    expect(tenses).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByRole('tab', { name: 'Các cấu trúc ngữ pháp (2)' })).toHaveAttribute('aria-selected', 'false')
    expect(screen.getByRole('tabpanel', { name: 'Các thì tiếng Anh (12)' })).toBeInTheDocument()

    expect(screen.getAllByRole('article')).toHaveLength(12)
    const first = within(card('Hiện tại đơn'))
    expect(first.getByText('Present Simple')).toBeInTheDocument()
    expect(first.getByText('S + V(s/es) + O')).toBeInTheDocument()
    expect(first.getByText('"She reviews new words every morning."')).toBeInTheDocument()
    expect(first.getByText('Cô ấy ôn từ mới mỗi buổi sáng.')).toBeInTheDocument()
    expect(first.getByText('Đã học')).toBeInTheDocument()
    expect(within(card('Hiện tại hoàn thành')).getByText('Đang ôn')).toBeInTheDocument()
    expect(within(card('Quá khứ đơn')).getByText('Chưa học')).toBeInTheDocument()
    expect(screen.queryByText('Đã nắm')).not.toBeInTheDocument()

    expect(screen.getByRole('link', { name: 'Thêm cấu trúc ngữ pháp' })).toHaveAttribute('href', '/grammar/new')
  })

  it('chuyển tab lưu trên ?tab= và mở đúng tab khi vào bằng địa chỉ', async () => {
    setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar')

    await user.click(await screen.findByRole('tab', { name: /Các cấu trúc ngữ pháp/ }))
    expect(currentUrl(router)).toBe('/grammar?tab=structures')
    expect(await screen.findByRole('link', { name: 'Câu bị động' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Các thì tiếng Anh (12)' })).toHaveAttribute('aria-selected', 'false')
    expect(screen.getAllByRole('article')).toHaveLength(2)
    // Cấu trúc không có ngoặc ⇒ chỉ hiện tên tiếng Việt.
    expect(within(card('Câu ước')).queryByText('Passive Voice')).not.toBeInTheDocument()
  })

  it('bấm vào thẻ mở Chi tiết đúng thẻ', async () => {
    setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar?tab=structures')

    await user.click(await screen.findByRole('link', { name: 'Câu bị động' }))
    expect(currentUrl(router)).toBe(`/grammar/${passive.id}`)
    expect(await screen.findByRole('heading', { level: 2, name: 'Câu bị động (Passive Voice)' })).toBeInTheDocument()
  })

  it('ô tìm ở Topbar lọc ngay trong tab đang mở theo tên, công thức, mô tả, không phân biệt dấu', async () => {
    const api = setup()
    let listCalls = 0
    server.use(
      http.get('/api/v1/grammar', ({ request }) => {
        listCalls += 1
        const kind = new URL(request.url).searchParams.get('kind') ?? 'TENSE'
        return HttpResponse.json({
          items: api.store.filter((t) => t.kind === kind),
          counts: { tenses: 12, structures: 2 },
        })
      }),
    )
    const user = userEvent.setup()
    renderApp('/grammar')
    await screen.findByRole('link', { name: 'Hiện tại đơn' })
    const callsBefore = listCalls

    const search = screen.getByRole('searchbox', { name: 'Tìm thì hoặc cấu trúc ngữ pháp' })
    await user.type(search, 'qua khu')
    expect(screen.getAllByRole('article')).toHaveLength(4)
    expect(screen.queryByRole('link', { name: 'Hiện tại đơn' })).not.toBeInTheDocument()

    await user.clear(search)
    await user.type(search, 'past perfect')
    expect(screen.getAllByRole('article')).toHaveLength(2)

    await user.clear(search)
    await user.type(search, 's/es')
    expect(screen.getAllByRole('article')).toHaveLength(1)

    await user.clear(search)
    await user.type(search, 'thói quen')
    expect(screen.getByRole('link', { name: 'Hiện tại đơn' })).toBeInTheDocument()
    expect(listCalls).toBe(callsBefore)

    // Cùng từ khóa ở tab kia chỉ lọc thẻ của tab đó.
    await user.clear(search)
    await user.type(search, 'bị động')
    expect(screen.queryAllByRole('article')).toHaveLength(0)
    await user.click(screen.getByRole('tab', { name: /Các cấu trúc ngữ pháp/ }))
    expect(await screen.findByRole('link', { name: 'Câu bị động' })).toBeInTheDocument()
    expect(screen.getAllByRole('article')).toHaveLength(1)
  })

  it('tìm không thấy kết quả thì có thông báo tương ứng', async () => {
    setup()
    const user = userEvent.setup()
    renderApp('/grammar')
    await screen.findByRole('link', { name: 'Hiện tại đơn' })

    await user.type(screen.getByRole('searchbox', { name: 'Tìm thì hoặc cấu trúc ngữ pháp' }), 'xyz')
    expect(screen.getByRole('status')).toHaveTextContent('Không tìm thấy thì nào khớp với "xyz".')
    expect(screen.queryAllByRole('article')).toHaveLength(0)

    await user.click(screen.getByRole('tab', { name: /Các cấu trúc ngữ pháp/ }))
    expect(await screen.findByText('Không tìm thấy cấu trúc nào khớp với "xyz".')).toBeInTheDocument()
  })

  it('tab cấu trúc của người dùng mới hiện trạng thái trống kèm nút Thêm', async () => {
    setup(TENSES)
    renderApp('/grammar?tab=structures')

    expect(await screen.findByRole('heading', { name: 'Bạn chưa có cấu trúc ngữ pháp nào' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: 'Các cấu trúc ngữ pháp (0)' })).toHaveAttribute('aria-selected', 'true')
    const panel = screen.getByRole('tabpanel')
    expect(within(panel).getByRole('link', { name: 'Thêm cấu trúc ngữ pháp' })).toHaveAttribute('href', '/grammar/new')
  })

  it('đang tải có chữ cho trình đọc màn hình; lỗi có nút Thử lại', async () => {
    let fail = true
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/grammar', () =>
        fail ? problem(500, 'INTERNAL_ERROR') : HttpResponse.json({ items: TENSES, counts: { tenses: 12, structures: 0 } }),
      ),
    )
    const user = userEvent.setup()
    renderApp('/grammar')

    expect(await screen.findByText('Đang tải ngữ pháp…')).toBeInTheDocument()
    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra, vui lòng thử lại.')
    fail = false
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('link', { name: 'Hiện tại đơn' })).toBeInTheDocument()
  })

  it('dùng được bằng bàn phím: mũi tên chuyển tab, Enter và Space mở thẻ', async () => {
    setup()
    const user = userEvent.setup()
    const { router } = renderApp('/grammar')
    await screen.findByRole('link', { name: 'Hiện tại đơn' })

    const tenses = screen.getByRole('tab', { name: 'Các thì tiếng Anh (12)' })
    tenses.focus()
    await user.keyboard('{ArrowRight}')
    const structures = screen.getByRole('tab', { name: /Các cấu trúc ngữ pháp/ })
    expect(structures).toHaveFocus()
    expect(structures).toHaveAttribute('aria-selected', 'true')
    expect(currentUrl(router)).toBe('/grammar?tab=structures')
    // Chỉ tab đang chọn nằm trong thứ tự Tab (roving tabindex).
    expect(tenses).toHaveAttribute('tabindex', '-1')

    // Tab: nút Thêm cấu trúc rồi tới thẻ đầu tiên.
    await screen.findByRole('link', { name: 'Câu bị động' })
    await user.tab()
    expect(screen.getByRole('link', { name: 'Thêm cấu trúc ngữ pháp' })).toHaveFocus()
    await user.tab()
    expect(screen.getByRole('link', { name: 'Câu bị động' })).toHaveFocus()
    await user.keyboard(' ')
    expect(currentUrl(router)).toBe(`/grammar/${passive.id}`)

    router.navigate('/grammar?tab=structures')
    const wishLink = await screen.findByRole('link', { name: 'Câu ước' })
    wishLink.focus()
    await user.keyboard('{Enter}')
    expect(currentUrl(router)).toBe(`/grammar/${wish.id}`)
  })
})
