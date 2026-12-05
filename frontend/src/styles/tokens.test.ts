/// <reference types="node" />
// css: false trong cấu hình Vitest khiến `?raw` của file .css trả chuỗi rỗng, nên đọc file trực tiếp.
import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8')
const tokensCss = read('./tokens.css')

describe('tokens.css', () => {
  it('nạp CSS của Material Symbols trong layer base để utility cỡ icon (text-[14px]…) thắng font-size 24px của gói', () => {
    expect(tokensCss).toContain('@import "material-symbols/outlined.css" layer(base);')
    // Import thẳng từ JS sẽ đưa CSS gói ra ngoài layer, và style ngoài layer luôn thắng utility của Tailwind.
    expect(read('../main.tsx')).not.toContain('material-symbols')
  })

  it('nút có cursor-pointer như Stitch (Tailwind v4 bỏ mặc định này)', () => {
    expect(tokensCss).toMatch(/button:not\(:disabled\)[^{]*\{\s*cursor: pointer;/)
  })
})
