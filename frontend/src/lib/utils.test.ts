import { describe, expect, it } from 'vitest'

import { cn } from './utils'

describe('cn', () => {
  it('giữ cỡ chữ tùy biến khi có class màu chữ đi sau', () => {
    expect(cn('font-label text-label-sm', 'text-on-secondary-container')).toBe(
      'font-label text-label-sm text-on-secondary-container',
    )
  })

  it('giữ cỡ chữ khi class màu chữ đứng trước', () => {
    expect(cn('text-primary', 'text-headline-md')).toBe('text-primary text-headline-md')
  })

  it('cỡ chữ sau thắng cỡ chữ trước', () => {
    expect(cn('text-label-sm', 'text-body-md')).toBe('text-body-md')
  })

  it('cỡ chữ tùy biến và cỡ chữ mặc định của Tailwind cùng một nhóm', () => {
    expect(cn('text-sm', 'text-title-lg')).toBe('text-title-lg')
    expect(cn('text-display-lg', 'text-display-lg-mobile')).toBe('text-display-lg-mobile')
  })

  it('màu chữ sau vẫn thắng màu chữ trước', () => {
    expect(cn('text-label-lg text-primary', 'text-on-primary')).toBe('text-label-lg text-on-primary')
  })

  it('font family tùy biến: lớp sau thắng, không đụng tới cỡ chữ', () => {
    expect(cn('font-body text-body-md', 'font-mono')).toBe('text-body-md font-mono')
    expect(cn('font-headline', 'font-semibold')).toBe('font-headline font-semibold')
  })
})
