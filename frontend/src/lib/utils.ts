import { clsx, type ClassValue } from 'clsx'
import { extendTailwindMerge } from 'tailwind-merge'

/**
 * twMerge mặc định không biết các token `--text-*` / `--font-*` trong `styles/tokens.css`,
 * nên coi `text-label-sm`… là màu chữ và bỏ đi khi gặp `text-primary`. Khai báo chúng để
 * cỡ chữ và màu chữ thuộc hai nhóm khác nhau. Thêm token mới thì thêm vào đây.
 */
const twMerge = extendTailwindMerge({
  extend: {
    classGroups: {
      'font-size': [
        {
          text: [
            'display-lg',
            'display-lg-mobile',
            'headline-lg',
            'headline-md',
            'title-lg',
            'title-md',
            'body-lg',
            'body-md',
            'label-lg',
            'label-sm',
            'mono-md',
          ],
        },
      ],
      'font-family': [{ font: ['display', 'headline', 'title', 'body', 'label', 'mono'] }],
    },
  },
})

/** Gộp class Tailwind, lớp sau thắng lớp trước (quy ước của shadcn/ui). */
export function cn(...inputs: ClassValue[]): string {
  return twMerge(clsx(inputs))
}
