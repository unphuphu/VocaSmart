import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers } from '@/test/categoryHandlers'
import { renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

describe('QuickAddWordDialog', () => {
  it('thêm nhanh từ Topbar vào danh mục đang xem, danh sách từ và số từ cập nhật ngay', async () => {
    const travel = category({ name: 'Du lịch' })
    const office = category({ name: 'Công sở' })
    const api = categoryHandlers([travel, office])
    server.use(...signedInHandlers(), ...api.handlers)
    renderApp(`/categories/${office.id}`)
    const user = userEvent.setup()

    expect(await screen.findByRole('heading', { name: 'Danh mục chưa có từ nào' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Thêm từ mới' }))
    const dialog = await screen.findByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    expect(await within(dialog).findByLabelText('Danh mục')).toHaveValue(office.id)
    await user.type(within(dialog).getByLabelText('Từ tiếng Anh'), 'meeting')
    await user.type(within(dialog).getByLabelText('Nghĩa tiếng Việt'), 'cuộc họp')
    await user.click(within(dialog).getByRole('button', { name: 'Lưu từ mới' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(api.words[0]).toMatchObject({ categoryId: office.id, term: 'meeting', partOfSpeech: null })
    const list = await screen.findByRole('list', { name: 'Từ vựng trong danh mục Công sở' })
    expect(within(list).getByText('meeting')).toBeInTheDocument()
    expect(await screen.findByText('1 từ vựng • 1 từ cần ôn tập hôm nay')).toBeInTheDocument()
  })

  it('bàn phím: giữ focus trong hộp thoại, Esc đóng và trả focus về nút mở; danh mục đã tải thì focus vào ô từ', async () => {
    const api = categoryHandlers([category({ name: 'Du lịch' })])
    server.use(...signedInHandlers(), ...api.handlers)
    renderApp('/categories')
    const user = userEvent.setup()

    const trigger = await screen.findByRole('button', { name: 'Thêm từ mới' })
    trigger.focus()
    await user.keyboard('{Enter}')
    let dialog = await screen.findByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    await within(dialog).findByLabelText('Từ tiếng Anh')
    for (let i = 0; i < 7; i++) {
      await user.tab()
      expect(dialog).toContainElement(document.activeElement as HTMLElement)
    }
    await user.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(trigger).toHaveFocus()

    await user.keyboard('{Enter}')
    dialog = await screen.findByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    await waitFor(() => expect(within(dialog).getByLabelText('Từ tiếng Anh')).toHaveFocus())
  })
})
