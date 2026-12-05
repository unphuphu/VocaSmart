import { z } from 'zod'

import { grammarMessages } from '@/features/grammar/messages'

const e = grammarMessages.form.errors

/**
 * Độ dài tối đa sau khi cắt khoảng trắng, khớp GrammarRequest ở backend (PRD 4.5, API_DESCRIPTION 5.3). Mô tả và ví
 * dụ không giới hạn (Q47).
 */
export const GRAMMAR_MAX = { title: 120, formula: 200 } as const

/** Tối đa 200 cấu trúc cá nhân mỗi người (PRD 4.5). */
export const GRAMMAR_LIMIT = 200

export const GRAMMAR_STATUSES = ['NOT_STARTED', 'REVIEWING', 'LEARNED'] as const

/**
 * Form Thêm / Sửa cấu trúc: bốn trường bắt buộc, kiểm tra sau khi cắt khoảng trắng hai đầu. Xuống dòng bên trong
 * ví dụ (câu tiếng Anh, dòng sau là nghĩa) được giữ.
 */
export const grammarSchema = z.object({
  title: z.string().trim().min(1, e.titleRequired).max(GRAMMAR_MAX.title, e.titleTooLong),
  formula: z.string().trim().min(1, e.formulaRequired).max(GRAMMAR_MAX.formula, e.formulaTooLong),
  description: z.string().trim().min(1, e.descriptionRequired),
  example: z.string().trim().min(1, e.exampleRequired),
  /** Bài học chi tiết, không bắt buộc, không giới hạn (Q48); backend coi chuỗi trống là không có. */
  details: z.string(),
  status: z.enum(GRAMMAR_STATUSES),
})

export type GrammarInput = z.input<typeof grammarSchema>
export type GrammarValues = z.output<typeof grammarSchema>
