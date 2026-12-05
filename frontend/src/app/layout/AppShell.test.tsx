import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { categoryHandlers } from '@/test/categoryHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('AppShell', () => {
  it('Tab đầu tiên là liên kết bỏ qua Sidebar, Enter đưa focus vào nội dung chính (WCAG 2.4.1)', async () => {
    server.use(...signedInHandlers(), ...categoryHandlers([]).handlers)
    renderApp('/categories')
    const user = userEvent.setup()

    await screen.findByRole('navigation', { name: 'Điều hướng chính' })
    await user.tab()
    const skip = screen.getByRole('link', { name: 'Bỏ qua, đến nội dung chính' })
    expect(skip).toHaveFocus()

    await user.keyboard('{Enter}')
    expect(screen.getByRole('main')).toHaveFocus()
    await user.tab()
    expect(screen.getByRole('main')).toContainElement(document.activeElement as HTMLElement)
  })
})
