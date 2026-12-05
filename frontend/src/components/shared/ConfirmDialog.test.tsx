import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'

import { ConfirmDialog } from '@/components/shared/ConfirmDialog'

function renderDialog(onConfirm = vi.fn()) {
  render(
    <ConfirmDialog
      trigger={<button type="button">Xóa danh mục</button>}
      title="Xóa danh mục?"
      description="Danh mục này có 3 từ, xóa sẽ mất cả 3 từ."
      confirmLabel="Xóa"
      destructive
      onConfirm={onConfirm}
    />,
  )
  return onConfirm
}

describe('ConfirmDialog', () => {
  it('mở bằng bàn phím, focus nằm trong hộp thoại và Esc đóng rồi trả focus về nút đã mở', async () => {
    renderDialog()
    const user = userEvent.setup()
    const trigger = screen.getByRole('button', { name: 'Xóa danh mục' })

    trigger.focus()
    await user.keyboard('{Enter}')
    const dialog = screen.getByRole('dialog', { name: 'Xóa danh mục?' })
    expect(dialog).toHaveAccessibleDescription('Danh mục này có 3 từ, xóa sẽ mất cả 3 từ.')
    expect(dialog).toContainElement(document.activeElement as HTMLElement)

    // Tab vòng quanh vẫn ở trong hộp thoại.
    await user.tab()
    await user.tab()
    await user.tab()
    expect(dialog).toContainElement(document.activeElement as HTMLElement)

    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(trigger).toHaveFocus()
  })

  it('bấm xác nhận gọi onConfirm; bấm Hủy thì đóng', async () => {
    const onConfirm = renderDialog()
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: 'Xóa danh mục' }))
    await user.click(screen.getByRole('button', { name: 'Xóa' }))
    expect(onConfirm).toHaveBeenCalledOnce()

    await user.click(screen.getByRole('button', { name: 'Hủy' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })
})
