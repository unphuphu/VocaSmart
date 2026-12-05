/// <reference types="node" />
import { readFileSync } from 'node:fs'

import { afterEach, describe, expect, it, vi } from 'vitest'

import { applyTheme, THEME_STORAGE_KEY } from '@/features/settings/theme'

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8')
const initScript = read('../../../public/theme-init.js')
const indexHtml = read('../../../index.html')

const html = () => document.documentElement

function mockSystemDark(matches: boolean) {
  vi.stubGlobal(
    'matchMedia',
    vi.fn((query: string) => ({
      matches: query === '(prefers-color-scheme: dark)' && matches,
      media: query,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    })),
  )
}

/** Chạy public/theme-init.js như trình duyệt chạy lúc tải trang. */
function runInitScript() {
  new Function(initScript)()
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('chống nháy màu lúc tải (kiến trúc 9.3)', () => {
  it('index.html nạp theme-init.js đồng bộ trong <head>, trước bundle, không có script inline (CSP)', () => {
    const head = indexHtml.slice(0, indexHtml.indexOf('</head>'))
    expect(head).toContain('<script src="/theme-init.js"></script>')
    expect(indexHtml.indexOf('/theme-init.js')).toBeLessThan(indexHtml.indexOf('/src/main.tsx'))
    // Mọi thẻ script đều có src: CSP `default-src 'self'` chặn script inline.
    for (const tag of indexHtml.match(/<script[^>]*>/g) ?? []) {
      expect(tag).toMatch(/\ssrc="/)
      expect(tag).not.toMatch(/\s(async|defer)\b/)
    }
  })

  it('bản sao DARK trong localStorage ⇒ đặt class dark ngay', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'DARK')
    runInitScript()
    expect(html()).toHaveClass('dark')
  })

  it('LIGHT ⇒ không đặt class dark dù hệ thống đang tối', () => {
    mockSystemDark(true)
    localStorage.setItem(THEME_STORAGE_KEY, 'LIGHT')
    runInitScript()
    expect(html()).not.toHaveClass('dark')
  })

  it('SYSTEM hoặc chưa có bản sao ⇒ theo hệ thống', () => {
    mockSystemDark(true)
    runInitScript()
    expect(html()).toHaveClass('dark')

    html().classList.remove('dark')
    mockSystemDark(false)
    localStorage.setItem(THEME_STORAGE_KEY, 'SYSTEM')
    runInitScript()
    expect(html()).not.toHaveClass('dark')
  })

  it('applyTheme dùng cùng khóa localStorage với theme-init.js', () => {
    applyTheme('DARK')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('DARK')
    expect(initScript).toContain(`'${THEME_STORAGE_KEY}'`)
    expect(html()).toHaveClass('dark')

    mockSystemDark(false)
    applyTheme('SYSTEM')
    expect(html()).not.toHaveClass('dark')
  })
})
