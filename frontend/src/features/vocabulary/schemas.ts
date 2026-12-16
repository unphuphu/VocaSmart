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
/** Tối đa 300 danh mục mỗi người (kiến trúc mục 11, Q60: mỗi chủ đề nhập vào là một danh mục). */
export const CATEGORY_LIMIT = 300

export const PARTS_OF_SPEECH = ['VERB', 'NOUN', 'ADJECTIVE', 'ADVERB', 'PHRASAL_VERB', 'PHRASE'] as const

/** Khớp WordRequest ở backend (kiến trúc mục 11): từ 1–80, nghĩa 1–200, ví dụ và nghĩa ví dụ ≤ 300. */
export const wordSchema = z.object({
  categoryId: z.string().min(1, e.categoryRequired),
  term: z.string().trim().min(1, e.termRequired).max(80, e.termTooLong),
  partOfSpeech: z.enum(PARTS_OF_SPEECH).nullable(),
  meaning: z.string().trim().min(1, e.meaningRequired).max(200, e.meaningTooLong),
  example: z.string().trim().max(300, e.exampleTooLong),
  exampleMeaning: z.string().trim().max(300, e.exampleMeaningTooLong),
})

export type WordInput = z.input<typeof wordSchema>
export type WordValues = z.output<typeof wordSchema>

/** Tối đa 5.000 từ mỗi người (kiến trúc mục 11). */
export const WORD_LIMIT = 5000
