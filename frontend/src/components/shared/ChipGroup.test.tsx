import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'

import { ChipGroup } from '@/components/shared/ChipGroup'

function Harness() {
  const [value, setValue] = useState<'all' | 'due'>('all')
  return (
    <ChipGroup
      label="Lọc danh mục"
      value={value}
      onChange={setValue}
      options={[
        { value: 'all', label: 'Tất cả', count: 4 },
        { value: 'due', label: 'Cần ôn hôm nay', count: 1 },
      ]}
    />
  )
}

describe('ChipGroup', () => {
  it('chip là nút có aria-pressed, chọn bằng bàn phím', async () => {
    render(<Harness />)
    const user = userEvent.setup()

    expect(screen.getByRole('group', { name: 'Lọc danh mục' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Tất cả \(4\)/ })).toHaveAttribute('aria-pressed', 'true')

    screen.getByRole('button', { name: /Cần ôn hôm nay \(1\)/ }).focus()
    await user.keyboard(' ')
    expect(screen.getByRole('button', { name: /Cần ôn hôm nay/ })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: /Tất cả/ })).toHaveAttribute('aria-pressed', 'false')
  })
})
