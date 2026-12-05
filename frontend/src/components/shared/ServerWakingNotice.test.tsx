import { act, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { ServerWakingNoticeView } from '@/components/shared/ServerWakingNotice'

describe('ServerWakingNotice', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })
  afterEach(() => {
    vi.useRealTimers()
  })

  it('chỉ hiện khi request chờ quá 3 giây và ẩn khi xong', () => {
    const { rerender } = render(<ServerWakingNoticeView busy />)

    act(() => vi.advanceTimersByTime(2999))
    expect(screen.queryByText('Đang kết nối máy chủ…')).not.toBeInTheDocument()

    act(() => vi.advanceTimersByTime(1))
    expect(screen.getByRole('status')).toHaveTextContent('Đang kết nối máy chủ…')

    rerender(<ServerWakingNoticeView busy={false} />)
    expect(screen.queryByText('Đang kết nối máy chủ…')).not.toBeInTheDocument()
  })

  it('request xong trước 3 giây thì không hiện', () => {
    const { rerender } = render(<ServerWakingNoticeView busy />)
    act(() => vi.advanceTimersByTime(1500))
    rerender(<ServerWakingNoticeView busy={false} />)
    act(() => vi.advanceTimersByTime(5000))

    expect(screen.queryByText('Đang kết nối máy chủ…')).not.toBeInTheDocument()
  })
})
