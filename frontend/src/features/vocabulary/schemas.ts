import { z } from 'zod'

import { vocabularyMessages } from '@/features/vocabulary/messages'

const e = vocabularyMessages.errors

/** Khớp CategoryRequest ở backend (kiến trúc mục 11): tên 1–60, mô tả ≤ 200, tính sau khi cắt khoảng trắng. */
export const categorySchema = z.object({
  name: z.string().trim().min(1, e.nameRequired).max(60, e.nameTooLong),
  description: z.string().trim().max(200, e.descriptionTooLong),
})

export type CategoryInput = z.input<typeof categorySchema>
export type CategoryValues = z.output<typeof categorySchema>

export const CATEGORY_NAME_MAX = 60
export const CATEGORY_DESCRIPTION_MAX = 200
/** Tối đa 100 danh mục mỗi người (kiến trúc mục 11). */
export const CATEGORY_LIMIT = 100
