import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { EmptyState } from '@/components/shared/EmptyState'

describe('EmptyState', () => {
  it('icon nằm trong vòng tròn căn giữa riêng, không gắn class icon lên chính vòng tròn (UI-05)', () => {
    render(<EmptyState icon="create_new_folder" title="Chưa có danh mục nào" />)

    const icon = screen.getByText('create_new_folder')
    expect(icon).toHaveClass('material-symbols-outlined')
    const circle = icon.parentElement!
    expect(circle).toHaveClass('flex', 'size-12', 'items-center', 'justify-center', 'rounded-full')
    expect(circle).not.toHaveClass('material-symbols-outlined')
    expect(circle).toHaveAttribute('aria-hidden', 'true')
    expect(screen.getByRole('heading', { name: 'Chưa có danh mục nào' })).toBeInTheDocument()
  })
})
