import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { SpeakButton } from '@/components/shared/SpeakButton'

class FakeUtterance {
  lang = ''
  voice: unknown = null
  readonly text: string
  constructor(text: string) {
    this.text = text
  }
}

describe('SpeakButton', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('không hiện gì khi trình duyệt không hỗ trợ giọng đọc', () => {
    const { container } = render(<SpeakButton text="airport" />)
    expect(container).toBeEmptyDOMElement()
  })

  it('đọc từ bằng giọng en-US', async () => {
    const speak = vi.fn()
    const cancel = vi.fn()
    const enUs = { lang: 'en-US', name: 'English' }
    vi.stubGlobal('speechSynthesis', { speak, cancel, getVoices: () => [{ lang: 'vi-VN' }, enUs] })
    vi.stubGlobal('SpeechSynthesisUtterance', FakeUtterance)

    render(<SpeakButton text="airport" />)
    await userEvent.setup().click(screen.getByRole('button', { name: 'Nghe phát âm từ airport' }))

    expect(cancel).toHaveBeenCalled()
    expect(speak).toHaveBeenCalledWith(expect.objectContaining({ text: 'airport', lang: 'en-US', voice: enUs }))
  })
})
