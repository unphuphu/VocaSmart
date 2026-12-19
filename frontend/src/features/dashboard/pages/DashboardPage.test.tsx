import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import type { Dashboard } from '@/features/dashboard/api'
import { problem, signedInHandlers } from '@/test/authHandlers'
import { dashboard, dashboardHandlers } from '@/test/dashboardHandlers'
import { lesson, lessonHandlers } from '@/test/lessonHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

function setup(data: Dashboard = dashboard()) {
  const api = dashboardHandlers(data)
  server.use(...signedInHandlers(), ...api.handlers)
  return { ...renderApp('/'), api }
}

const greeting = (due: number) => screen.findByRole('heading', { level: 1, name: `Chào Minh Anh, hôm nay có ${due} từ cần ôn` })
const reviewCard = () => screen.getByRole('article', { name: 'Kiểm tra từ mới' })
const skills = () => screen.getByRole('region', { name: 'Luyện tập kỹ năng' })
const categoriesCard = () => screen.getByRole('article', { name: 'Danh mục từ mới' })

describe('DashboardPage', () => {
  it('hiện lời chào, ngày và tiến độ ngày từ API', async () => {
    setup()

    await greeting(7)
    expect(screen.getByText('Thứ Bảy, 05/12 • Duy trì nhịp học đều đặn mỗi ngày')).toBeInTheDocument()
    expect(within(reviewCard()).getByText('Đã ôn 3 trên 30 từ hôm nay').parentElement).toHaveTextContent('3 / 30')
    expect(within(reviewCard()).getByText('7 thẻ cần ôn tập')).toBeInTheDocument()
  })

  it('thẻ mẫu lật được và hai nút dẫn tới phiên Flashcard / bài kiểm tra theo ngày', async () => {
    const user = userEvent.setup()
    setup()
    await greeting(7)

    const card = reviewCard()
    expect(within(card).getByText('Du lịch • Tính từ')).toBeInTheDocument()
    expect(within(card).getByText('diligent')).toBeInTheDocument()
    expect(within(card).queryByText('chăm chỉ, cần cù')).not.toBeInTheDocument()

    await user.click(within(card).getByRole('button', { name: 'Lật xem nghĩa tiếng Việt' }))
    expect(within(card).getByText('chăm chỉ, cần cù')).toBeInTheDocument()
    expect(within(card).getByText(/She is a diligent student\./)).toBeInTheDocument()
    await user.click(within(card).getByRole('button', { name: 'Xem lại từ tiếng Anh' }))
    expect(within(card).getByText('diligent')).toBeInTheDocument()

    expect(within(card).getByRole('link', { name: 'Bắt đầu ôn Flashcard' })).toHaveAttribute(
      'href',
      '/review?mode=flashcard',
    )
    expect(within(card).getByRole('link', { name: 'Làm bài kiểm tra' })).toHaveAttribute('href', '/review?mode=daily')
  })

  it('chip chế độ đổi nút chính và dòng mô tả', async () => {
    const user = userEvent.setup()
    setup()
    await greeting(7)
    const card = reviewCard()
    const chips = within(card).getByRole('group', { name: 'Chế độ kiểm tra từ mới' })

    expect(within(chips).getByRole('button', { name: /Flashcard/ })).toHaveAttribute('aria-pressed', 'true')
    await user.click(within(chips).getByRole('button', { name: 'Theo tuần' }))
    expect(within(chips).getByRole('button', { name: /Theo tuần/ })).toHaveAttribute('aria-pressed', 'true')
    expect(within(card).getByRole('link', { name: 'Kiểm tra từ theo tuần' })).toHaveAttribute(
      'href',
      '/review?mode=weekly',
    )

    await user.click(within(chips).getByRole('button', { name: 'Theo danh mục' }))
    expect(within(card).getByText('Chọn một trong 4 danh mục của bạn')).toBeInTheDocument()
    expect(within(card).getByRole('link', { name: 'Kiểm tra theo danh mục' })).toHaveAttribute(
      'href',
      '/review?mode=category',
    )
  })

  it('hiện danh mục, thẻ Ngữ pháp và ba thẻ "Sắp ra mắt" theo dữ liệu thật', async () => {
    setup()
    await greeting(7)

    const cats = categoriesCard()
    expect(within(cats).getByRole('link', { name: 'Quản lý' })).toHaveAttribute('href', '/categories')
    const travel = within(cats).getByRole('link', { name: /Du lịch/ })
    expect(travel).toHaveAttribute('href', '/categories/c-1')
    expect(travel).toHaveTextContent('5 từ cần ôn hôm nay')
    expect(travel).toHaveTextContent('41')
    expect(within(cats).getByRole('link', { name: /Phỏng vấn/ })).toHaveTextContent('2 từ cần ôn hôm nay')
    expect(within(cats).getByRole('link', { name: /Ẩm thực/ })).toHaveTextContent('0 từ cần ôn hôm nay')
    expect(within(cats).getByRole('link', { name: 'Tạo danh mục mới' })).toHaveAttribute('href', '/categories/new')

    const grammar = within(skills()).getByRole('link', { name: /Ngữ pháp tiếng Anh/ })
    expect(grammar).toHaveAttribute('href', '/grammar')
    expect(grammar).toHaveTextContent('12 thì cơ bản & 2 cấu trúc của bạn')
    expect(grammar).toHaveTextContent('Đang học: Hiện tại hoàn thành')
    expect(grammar).toHaveTextContent('4/12 thì')

    expect(within(skills()).getAllByText('Sắp ra mắt')).toHaveLength(3)
    for (const name of ['Dịch tiếng Anh', 'Luyện Shadowing', 'Chat AI']) {
      expect(within(skills()).queryByRole('link', { name: new RegExp(name) })).not.toBeInTheDocument()
      expect(within(skills()).getByRole('heading', { name })).toBeInTheDocument()
    }
  })

  it('không có từ đến hạn: thẻ mẫu hiện trạng thái trống, mọi thì đã học', async () => {
    setup(
      dashboard({
        dueToday: 0,
        sampleCard: null,
        grammar: { tenseCount: 12, structureCount: 0, learnedTenses: 12, currentTense: null },
      }),
    )
    await greeting(0)

    expect(within(reviewCard()).getByText('Bạn đã ôn hết từ đến hạn hôm nay')).toBeInTheDocument()
    expect(within(reviewCard()).getByRole('link', { name: 'Làm bài kiểm tra' })).toBeInTheDocument()
    const grammar = within(skills()).getByRole('link', { name: /Ngữ pháp tiếng Anh/ })
    expect(grammar).toHaveTextContent('Đã học xong các thì')
    expect(grammar).toHaveTextContent('12/12 thì')
  })

  it('người dùng mới thấy lời mời tạo danh mục đầu tiên', async () => {
    setup(
      dashboard({
        dueToday: 0,
        reviewedToday: 0,
        dailyGoal: 25,
        totalWords: 0,
        categoryCount: 0,
        sampleCard: null,
        categories: [],
        grammar: {
          tenseCount: 12,
          structureCount: 0,
          learnedTenses: 0,
          currentTense: { id: '00000000-0000-4000-a000-000000000001', titleVi: 'Hiện tại đơn', titleEn: 'Present Simple' },
        },
      }),
    )
    await greeting(0)

    const card = reviewCard()
    expect(within(card).getByRole('heading', { name: 'Bạn chưa có từ nào, hãy tạo danh mục đầu tiên' })).toBeInTheDocument()
    expect(within(card).getByRole('link', { name: 'Tạo danh mục mới' })).toHaveAttribute('href', '/categories/new')
    expect(within(card).queryByRole('group', { name: 'Chế độ kiểm tra từ mới' })).not.toBeInTheDocument()
    expect(within(card).queryByRole('link', { name: 'Bắt đầu ôn Flashcard' })).not.toBeInTheDocument()
    expect(within(card).getByText('Đã ôn 0 trên 25 từ hôm nay')).toBeInTheDocument()
    expect(within(categoriesCard()).getByText('Bạn chưa có danh mục nào.')).toBeInTheDocument()
  })

  it('đã có danh mục nhưng chưa có từ: mời thêm từ đầu tiên', async () => {
    setup(dashboard({ dueToday: 0, totalWords: 0, categoryCount: 1, sampleCard: null }))
    await greeting(0)

    const card = reviewCard()
    expect(within(card).getByRole('heading', { name: 'Bạn chưa có từ nào, hãy thêm từ đầu tiên' })).toBeInTheDocument()
    expect(within(card).getByRole('link', { name: 'Thêm từ mới' })).toHaveAttribute('href', '/words/new')
  })

  it('đang tải: hiện khung chờ và chữ "Đang tải"', async () => {
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/dashboard', async () => {
        await delay('infinite')
        return HttpResponse.json(dashboard())
      }),
      http.get('/api/v1/dashboard/calendar', async () => {
        await delay('infinite')
        return HttpResponse.json({})
      }),
    )
    renderApp('/')

    expect(await screen.findByText('Đang tải Tổng quan…')).toHaveAttribute('role', 'status')
    expect(screen.getByRole('heading', { level: 1, name: 'Chào Minh Anh' })).toBeInTheDocument()
    expect(screen.queryByRole('article', { name: 'Kiểm tra từ mới' })).not.toBeInTheDocument()
  })

  it('lỗi: hiện thông báo và thử lại được', async () => {
    const user = userEvent.setup()
    let fail = true
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/dashboard', () => (fail ? problem(500, 'INTERNAL_ERROR') : HttpResponse.json(dashboard()))),
      ...dashboardHandlers().handlers,
    )
    renderApp('/')

    const alert = await screen.findByRole('alert')
    fail = false
    await user.click(within(alert).getByRole('button', { name: 'Thử lại' }))
    await greeting(7)
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('lịch học: đánh dấu ngày đã học, hôm nay và chuyển tháng', async () => {
    const user = userEvent.setup()
    const { api } = setup()
    await greeting(7)

    const grid = await screen.findByRole('grid', { name: 'Tháng 12, 2026' })
    expect(within(grid).getByRole('gridcell', { name: '1 tháng 12, 2026, đã học' })).toBeInTheDocument()
    expect(within(grid).getByRole('gridcell', { name: '2 tháng 12, 2026, chưa học' })).toBeInTheDocument()
    expect(within(grid).getByRole('gridcell', { name: '5 tháng 12, 2026, hôm nay, đã học' })).toHaveAttribute(
      'aria-current',
      'date',
    )
    expect(screen.getByText('3 / 31 ngày')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tháng sau' })).toBeDisabled()
    expect(api.calendarMonths).toEqual([null])

    await user.click(screen.getByRole('button', { name: 'Tháng trước' }))
    const november = await screen.findByRole('grid', { name: 'Tháng 11, 2026' })
    expect(within(november).getByRole('gridcell', { name: '20 tháng 11, 2026, đã học' })).toBeInTheDocument()
    expect(screen.getByText('1 / 30 ngày')).toBeInTheDocument()
    expect(api.calendarMonths).toContain('2026-11')

    await user.click(screen.getByRole('button', { name: 'Tháng sau' }))
    await screen.findByRole('grid', { name: 'Tháng 12, 2026' })
    await waitFor(() => expect(screen.getByRole('button', { name: 'Tháng sau' })).toBeDisabled())
  })

  it('lịch học lỗi không làm hỏng phần còn lại của Tổng quan', async () => {
    server.use(
      ...signedInHandlers(),
      http.get('/api/v1/dashboard/calendar', () => problem(500, 'INTERNAL_ERROR')),
      ...dashboardHandlers().handlers,
    )
    renderApp('/')

    await greeting(7)
    const alert = await screen.findByRole('alert')
    expect(within(alert).getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(reviewCard()).toBeInTheDocument()
  })

  it('thẻ Lộ trình hiện buổi đang học, số từ cần ôn của buổi và nút xem lại', async () => {
    setup()
    server.use(
      ...lessonHandlers([
        lesson(1, { status: 'DONE' }),
        lesson(20, { title: 'Máy tính & Internet', status: 'IN_PROGRESS', dueCount: 7 }),
      ]).handlers,
    )
    renderApp('/')

    const card = await screen.findByRole('region', { name: 'Đang học: Buổi 20 / 90' })
    expect(within(card).getByText('Máy tính & Internet')).toBeInTheDocument()
    expect(within(card).getByText('7 từ của buổi này cần ôn hôm nay')).toBeInTheDocument()
    expect(within(card).getByRole('link', { name: 'Xem lại Buổi 20' })).toHaveAttribute('href', '/lessons/20')
    expect(within(card).getByRole('link', { name: 'Nhập Buổi 21' })).toHaveAttribute('href', '/import')
  })

  it('chưa nhập buổi nào thì thẻ Lộ trình mời nhập buổi đầu tiên', async () => {
    setup()
    server.use(...lessonHandlers([]).handlers)
    renderApp('/')

    const card = await screen.findByRole('region', { name: 'Chưa bắt đầu lộ trình' })
    expect(within(card).getByRole('link', { name: 'Nhập buổi học đầu tiên' })).toHaveAttribute('href', '/import')
  })

  it('thẻ Hôm nay học gì: ôn từ đến hạn, học tiếp buổi nhỏ nhất chưa xong và luyện tập buổi đó', async () => {
    setup(dashboard({ dueToday: 420, reviewedToday: 12, dailyGoal: 30 }))
    server.use(
      ...lessonHandlers([
        lesson(1, { status: 'DONE' }),
        lesson(4, { title: 'Nhà cửa', wordCount: 40, dueCount: 38, practiceBestPercent: 72 }),
        lesson(31, { title: 'Báo cáo' }),
      ]).handlers,
    )
    renderApp('/')

    const card = await screen.findByRole('article', { name: 'Hôm nay học gì' })
    expect(await within(card).findByRole('link', { name: 'Học tiếp Buổi 4' })).toHaveAttribute('href', '/lessons/4')
    const tasks = within(card).getByRole('list', { name: 'Hôm nay học gì' })
    const items = within(tasks).getAllByRole('listitem')
    expect(items).toHaveLength(3)
    expect(items[0]).toHaveTextContent('Ôn từ đến hạn (Chưa làm)')
    expect(items[0]).toHaveTextContent('Còn 420 từ đến hạn, hôm nay đã ôn 12/30 từ.')
    expect(within(items[0]!).getByRole('link', { name: 'Ôn 50 từ lâu nhất' })).toHaveAttribute(
      'href',
      '/review?mode=flashcard',
    )
    expect(items[1]).toHaveTextContent('Học Buổi 4: Nhà cửa')
    expect(items[1]).toHaveTextContent('40 từ mới, 38 từ của buổi đang đến hạn ôn.')
    expect(items[2]).toHaveTextContent('Luyện tập Buổi 4 (Chưa làm)')
    expect(items[2]).toHaveTextContent('Điểm cao nhất 72%.')
    expect(within(items[2]!).getByRole('link', { name: 'Luyện tập' })).toHaveAttribute('href', '/lessons/4/practice')
    expect(card).toHaveTextContent('0/3 việc đã xong')
  })

  it('thẻ Hôm nay học gì đánh dấu xong khi đạt mục tiêu ôn và đã luyện tập hôm nay', async () => {
    setup(dashboard({ dueToday: 5, reviewedToday: 30, dailyGoal: 30 }))
    server.use(
      ...lessonHandlers([
        lesson(4, { status: 'IN_PROGRESS', lastPracticedOn: '2026-12-05', practiceBestPercent: 64 }),
        lesson(5),
      ]).handlers,
    )
    renderApp('/')

    const card = await screen.findByRole('article', { name: 'Hôm nay học gì' })
    expect(await within(card).findByText('2/3 việc đã xong')).toBeInTheDocument()
    const items = within(card).getAllByRole('listitem')
    expect(items[0]).toHaveTextContent('Ôn từ đến hạn (Đã xong)')
    expect(items[2]).toHaveTextContent('Bạn đã luyện tập hôm nay, điểm cao nhất 64%.')
  })

  it('học hết các buổi đã nhập thì thẻ Hôm nay học gì mời nhập buổi tiếp theo', async () => {
    setup(dashboard({ dueToday: 0 }))
    server.use(...lessonHandlers([lesson(1, { status: 'DONE' })]).handlers)
    renderApp('/')

    const card = await screen.findByRole('article', { name: 'Hôm nay học gì' })
    expect(await within(card).findByText('Đã học hết các buổi đã nhập')).toBeInTheDocument()
    expect(within(card).getByRole('link', { name: 'Nhập buổi học' })).toHaveAttribute('href', '/import')
    expect(within(card).queryByRole('link', { name: /Học tiếp/ })).not.toBeInTheDocument()
    expect(card).toHaveTextContent('Không còn từ nào đến hạn hôm nay.')
  })
})
