import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('AddWordLink', () => {
  it('ở trang không gắn danh mục thì mở /words/new, chọn sẵn danh mục đầu tiên', async () => {
    const travel = category({ name: 'Du lịch' })
    server.use(...signedInHandlers(), ...categoryHandlers([travel]).handlers)
    const { router } = renderApp('/')
    const user = userEvent.setup()

    const link = await screen.findByRole('link', { name: 'Thêm từ mới' })
    expect(link).toHaveAttribute('href', '/words/new')
    await user.click(link)
    expect(currentUrl(router)).toBe('/words/new')
    expect(await screen.findByLabelText('Danh mục lưu trữ')).toHaveValue(travel.id)
  })
})
