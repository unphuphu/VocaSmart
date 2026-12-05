import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { QueryClientProvider } from '@tanstack/react-query'
import { createMemoryRouter, RouterProvider, useLocation } from 'react-router'
import { describe, expect, it } from 'vitest'

import { createQueryClient } from '@/app/queryClient'
import type { SearchItem } from '@/features/search/api'
import { GlobalSearch } from '@/app/layout/GlobalSearch'
import { problem, signedInHandlers } from '@/test/authHandlers'
import { dashboard, dashboardHandlers } from '@/test/dashboardHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const WORD: SearchItem = {
  type: 'WORD',
  id: '10000000-0000-4000-a000-000000000001',
  title: 'Kiên cường',
  subtitle: 'resilient',
  categoryId: '20000000-0000-4000-a000-000000000001',
}

const TENSE: SearchItem = {
  type: 'TENSE',
  id: '00000000-0000-4000-a000-000000000003',
  title: 'Present Perfect',
  subtitle: 'Hiện tại hoàn thành',
  categoryId: null,
}

/** Backend giả của `/search`; `queries` ghi lại từng `q` để kiểm tra debounce. */
function searchHandlers(items: SearchItem[] = [WORD, TENSE]) {
  const queries: string[] = []
  return {
    queries,
    handlers: [
      http.get('/api/v1/search', ({ request }) => {
        queries.push(new URL(request.url).searchParams.get('q') ?? '')
        return HttpResponse.json({ items })
      }),
    ],
  }
}

function LocationProbe() {
  const location = useLocation()
  return <output data-testid="location">{`${location.pathname}${location.search}`}</output>
}

/** Dựng riêng ô tìm trong router bộ nhớ để kiểm tra điều hướng mà không cần tải cả trang đích. */
function renderSearch() {
  const queryClient = createQueryClient()
  queryClient.setDefaultOptions({ queries: { retry: false } })
  const router = createMemoryRouter(
    [
      {
        path: '/',
        element: (
          <>
            <GlobalSearch />
            <LocationProbe />
          </>
        ),
      },
      { path: '/categories/:id', element: <LocationProbe /> },
      { path: '/grammar/:id', element: <LocationProbe /> },
    ],
    { initialEntries: ['/'] },
  )
  const view = render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return { ...view, router }
}

const combobox = () => screen.getByRole('combobox', { name: 'Tìm từ vựng, thì hoặc cấu trúc' })

describe('GlobalSearch', () => {
  it('chờ ngừng gõ 250 ms rồi mới gọi API và hiện gợi ý từ vựng lẫn ngữ pháp', async () => {
    const api = searchHandlers()
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'kien')

    expect(api.queries).toHaveLength(0)
    expect(combobox()).toHaveAttribute('aria-expanded', 'true')
    expect(await screen.findAllByRole('option')).toHaveLength(2)
    expect(api.queries).toEqual(['kien'])
    // Tên gợi ý lấy từ chữ đang hiển thị (tiêu đề, phụ đề, loại), không đặt aria-label riêng để khỏi lệch với chữ nhìn
    // thấy (WCAG 2.5.3, axe label-content-name-mismatch).
    for (const option of screen.getAllByRole('option')) expect(option).not.toHaveAttribute('aria-label')
    expect(screen.getByRole('option', { name: /^Kiên cường\s*resilient\s*Từ vựng$/ })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: /^Present Perfect\s*Hiện tại hoàn thành\s*Thì tiếng Anh$/ })).toBeInTheDocument()
  })

  it('không gọi API khi mới gõ một ký tự và không mở danh sách', async () => {
    const api = searchHandlers()
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'k')
    await act(async () => {
      await new Promise((resolve) => setTimeout(resolve, 300))
    })

    expect(api.queries).toHaveLength(0)
    expect(combobox()).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
  })

  it('điều hướng bằng mũi tên, Enter và cập nhật aria-activedescendant', async () => {
    const api = searchHandlers()
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'kien')
    await screen.findAllByRole('option')

    await user.keyboard('{ArrowDown}')
    let options = screen.getAllByRole('option')
    expect(options[0]).toHaveAttribute('aria-selected', 'true')
    expect(combobox()).toHaveAttribute('aria-activedescendant', options[0]!.id)

    await user.keyboard('{ArrowDown}')
    options = screen.getAllByRole('option')
    expect(options[1]).toHaveAttribute('aria-selected', 'true')

    await user.keyboard('{Enter}')
    await waitFor(() =>
      expect(screen.getByTestId('location')).toHaveTextContent(`/grammar/${TENSE.id}`),
    )
  })

  it('chọn từ vựng thì mở danh mục kèm ?q= để lọc đúng từ', async () => {
    const api = searchHandlers()
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'kien')
    await screen.findAllByRole('option')
    await user.keyboard('{ArrowDown}{Enter}')

    await waitFor(() =>
      expect(screen.getByTestId('location')).toHaveTextContent(
        `/categories/${WORD.categoryId}?q=Ki%C3%AAn%20c%C6%B0%E1%BB%9Dng`,
      ),
    )
  })

  it('Esc đóng danh sách gợi ý', async () => {
    const api = searchHandlers()
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'kien')
    await screen.findAllByRole('option')

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('listbox')).not.toBeInTheDocument()
    expect(combobox()).toHaveAttribute('aria-expanded', 'false')
  })

  it('báo lỗi khi API gợi ý thất bại', async () => {
    server.use(http.get('/api/v1/search', () => problem(500, 'UNKNOWN')))
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'kien')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được gợi ý, vui lòng thử lại.')
  })

  it('hiện thông báo khi không có kết quả', async () => {
    const api = searchHandlers([])
    server.use(...api.handlers)
    const user = userEvent.setup()
    renderSearch()

    await user.type(combobox(), 'xyz')

    expect(await screen.findByText('Không tìm thấy từ vựng hay ngữ pháp phù hợp')).toBeInTheDocument()
  })

  it('xuất hiện ở Topbar của các trang không tự lọc, ví dụ Tổng quan', async () => {
    const dashboardApi = dashboardHandlers(dashboard())
    server.use(...signedInHandlers(), ...dashboardApi.handlers)

    renderApp('/')

    expect(await screen.findByRole('combobox', { name: 'Tìm từ vựng, thì hoặc cấu trúc' })).toBeInTheDocument()
  })
})
