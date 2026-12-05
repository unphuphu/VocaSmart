/// <reference types="node" />
// css: false trong cấu hình Vitest nên đọc thẳng file tokens.css.
import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

// Đường dẫn qua biến: Vite viết lại `new URL('<chuỗi>', import.meta.url)` thành URL asset, không đọc được bằng fs.
const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8')
const css = read('./tokens.css')

function block(start: string): string {
  const from = css.indexOf(start)
  return css.slice(from, css.indexOf('\n}', from))
}

function colors(source: string): Record<string, string> {
  const result: Record<string, string> = {}
  for (const [, name, hex] of source.matchAll(/--color-([a-z-]+):\s*(#[0-9a-f]{6})/gi)) {
    result[name!] = hex!
  }
  return result
}

const light = colors(block('@theme {'))
const dark = { ...light, ...colors(block('.dark {')) }

function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * r! + 0.7152 * g! + 0.0722 * b!
}

function ratio(foreground: string, background: string): number {
  const [a, b] = [luminance(foreground), luminance(background)].sort((x, y) => y - x)
  return (a! + 0.05) / (b! + 0.05)
}

/** Cặp chữ/nền dùng trên màn Cài đặt và khung ứng dụng; chữ thường cần ≥ 4.5:1 (WCAG 2.2 AA, 1.4.3). */
const TEXT_PAIRS: [string, string][] = [
  ['on-surface', 'surface'],
  ['on-surface', 'surface-container-lowest'],
  ['on-surface-variant', 'surface'],
  ['on-surface-variant', 'surface-container-lowest'],
  ['on-surface-variant', 'surface-container-low'],
  ['primary', 'surface-container-lowest'],
  ['on-primary', 'primary'],
  ['on-primary', 'primary-container'],
  ['on-secondary-container', 'secondary-container'],
  ['error', 'surface-container-lowest'],
  ['on-error', 'error'],
]

describe.each([
  ['sáng', light],
  ['tối', dark],
])('tương phản chế độ %s', (_mode, palette) => {
  it.each(TEXT_PAIRS)('%s trên %s đạt AA (≥ 4.5:1)', (foreground, background) => {
    expect(palette[foreground], foreground).toBeDefined()
    expect(palette[background], background).toBeDefined()
    expect(ratio(palette[foreground]!, palette[background]!)).toBeGreaterThanOrEqual(4.5)
  })

  it('viền ô chọn (primary) trên nền thẻ đạt 3:1 (1.4.11)', () => {
    expect(ratio(palette.primary!, palette['surface-container-lowest']!)).toBeGreaterThanOrEqual(3)
  })
})
