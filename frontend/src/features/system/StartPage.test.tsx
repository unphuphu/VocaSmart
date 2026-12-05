import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { createQueryClient } from '@/app/queryClient'
import { StartPage } from '@/features/system/StartPage'
import { server } from '@/test/server'

function renderPage() {
  const client = createQueryClient()
  client.setDefaultOptions({ queries: { retry: false } })
  return render(
    <QueryClientProvider client={client}>
      <StartPage />
    </QueryClientProvider>,
  )
}

describe('StartPage', () => {
  it('hiện trạng thái đang tải rồi đã kết nối', async () => {
    server.use(http.get('/api/v1/auth/csrf', () => HttpResponse.json({ inviteRequired: false })))

    renderPage()

    expect(screen.getByText('Đang kết nối máy chủ…')).toBeInTheDocument()
    expect(await screen.findByText('Đã kết nối máy chủ.')).toBeInTheDocument()
  })

  it('hiện lỗi tiếng Việt và thử lại được bằng bàn phím', async () => {
    let calls = 0
    server.use(
      http.get('/api/v1/auth/csrf', () => {
        calls++
        return calls === 1 ? HttpResponse.error() : HttpResponse.json({ inviteRequired: true })
      }),
    )

    renderPage()

    expect(await screen.findByRole('alert')).toHaveTextContent('Không kết nối được máy chủ')
    const user = userEvent.setup()
    await user.tab()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toHaveFocus()
    await user.keyboard('{Enter}')
    expect(await screen.findByText('Đã kết nối máy chủ.')).toBeInTheDocument()
  })
})
