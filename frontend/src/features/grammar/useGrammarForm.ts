import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm, type FieldErrors, type UseFormSetError } from 'react-hook-form'

import type { GrammarRequest, GrammarTopic } from '@/features/grammar/api'
import { useSaveGrammarTopic } from '@/features/grammar/hooks'
import { grammarMessages } from '@/features/grammar/messages'
import { GRAMMAR_LIMIT, grammarSchema, type GrammarInput, type GrammarValues } from '@/features/grammar/schemas'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const m = grammarMessages.form
const FIELDS = ['title', 'formula', 'description', 'example'] as const

export const emptyGrammarInput: GrammarInput = {
  title: '',
  formula: '',
  description: '',
  example: '',
  details: '',
  status: 'NOT_STARTED',
}

/** Có ô bắt buộc đang trống ⇒ hiện câu chung của PRD 4.5 "Vui lòng nhập đầy đủ…". */
export function hasMissingField(errors: FieldErrors<GrammarInput>): boolean {
  return FIELDS.some((field) => errors[field]?.type === 'too_small')
}

interface Options {
  /** Có cấu trúc ⇒ sửa; không có ⇒ thêm mới. */
  topic?: GrammarTopic
  onSaved: (topic: GrammarTopic) => void
}

/**
 * Form Thêm / Sửa cấu trúc ngữ pháp. Thêm mới mở trống, chỉ có placeholder; sửa thì điền lại đúng chuỗi `title`
 * người dùng đã nhập. Lỗi của backend (ProblemDetail) được đưa về đúng ô hoặc thông báo chung trên form.
 */
export function useGrammarForm({ topic, onSaved }: Options) {
  const save = useSaveGrammarTopic(topic?.id)
  const [formError, setFormError] = useState<string | null>(null)

  const form = useForm<GrammarInput, unknown, GrammarValues>({
    resolver: zodResolver(grammarSchema),
    defaultValues: topic
      ? {
          title: topic.title,
          formula: topic.formula,
          description: topic.description,
          example: topic.example,
          details: topic.details ?? '',
          status: topic.status,
        }
      : emptyGrammarInput,
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    const body: GrammarRequest = values
    try {
      onSaved(await save.mutateAsync(body))
    } catch (error) {
      setFormError(serverMessage(error, form.setError))
    }
  })

  return { form, onSubmit, formError, pending: save.isPending }
}

type SetError = UseFormSetError<GrammarInput>

/** Câu lỗi chung cho form, hoặc `null` khi lỗi đã gắn vào từng ô. */
function serverMessage(error: unknown, setError: SetError): string | null {
  if (!(error instanceof ApiError)) return errorMessage(error)
  switch (error.code) {
    case 'LIMIT_EXCEEDED':
      return m.limitExceeded(GRAMMAR_LIMIT)
    case 'GRAMMAR_READONLY':
      return m.readonly
    case 'NOT_FOUND':
      return m.goneDescription
    case 'VALIDATION_ERROR': {
      // Backend kiểm tra lại cùng quy tắc (`NotBlank`/`Size`); ô nào sai thì gắn lỗi vào đúng ô đó.
      const fields = FIELDS.filter((field) => error.errors[field])
      fields.forEach((field, index) => {
        const blank = error.errors[field] === 'NotBlank'
        // Chỉ tiêu đề và công thức có giới hạn độ dài; mô tả và ví dụ chỉ có thể bị báo trống (Q47).
        const message =
          blank || (field !== 'title' && field !== 'formula') ? m.errors[`${field}Required`] : m.errors[`${field}TooLong`]
        setError(field, { type: blank ? 'too_small' : 'too_big', message }, { shouldFocus: index === 0 })
      })
      return fields.length > 0 ? null : errorMessage(error)
    }
    default:
      return errorMessage(error)
  }
}
