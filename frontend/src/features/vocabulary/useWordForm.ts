import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'

import type { Word, WordRequest } from '@/features/vocabulary/api'
import { useCreateWord, useUpdateWord } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { WORD_LIMIT, wordSchema, type WordInput, type WordValues } from '@/features/vocabulary/schemas'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

interface Options {
  /** Có từ ⇒ sửa; không có ⇒ thêm mới. */
  word?: Word
  defaultCategoryId?: string
  /** Điền sẵn từ, nghĩa và từ loại khi thêm mới (ví dụ lưu từ nổi bật từ màn Dịch). */
  initial?: Partial<Pick<WordInput, 'term' | 'meaning' | 'partOfSpeech'>>
  onSaved: (word: Word, values: WordValues) => void
}

export function emptyWordInput(categoryId = ''): WordInput {
  return { categoryId, term: '', partOfSpeech: null, meaning: '', example: '', exampleMeaning: '' }
}

function toRequest(values: WordValues): WordRequest {
  return {
    categoryId: values.categoryId,
    term: values.term,
    partOfSpeech: values.partOfSpeech ?? undefined,
    meaning: values.meaning,
    example: values.example || undefined,
    exampleMeaning: values.exampleMeaning || undefined,
  }
}

/**
 * Form thêm / sửa từ dùng chung cho trang Thêm từ mới, trang Sửa từ và hộp thoại thêm nhanh. Form thêm mới mở trống,
 * chỉ có placeholder. Lỗi của backend được đưa về đúng ô (trùng từ, danh mục mất) hoặc thông báo chung.
 */
export function useWordForm({ word, defaultCategoryId, initial, onSaved }: Options) {
  const create = useCreateWord()
  const update = useUpdateWord()
  const [formError, setFormError] = useState<string | null>(null)

  const form = useForm<WordInput, unknown, WordValues>({
    resolver: zodResolver(wordSchema),
    defaultValues: word
      ? {
          categoryId: word.categoryId,
          term: word.term,
          partOfSpeech: word.partOfSpeech,
          meaning: word.meaning,
          example: word.example ?? '',
          exampleMeaning: word.exampleMeaning ?? '',
        }
      : { ...emptyWordInput(defaultCategoryId), ...initial },
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    const body = toRequest(values)
    try {
      const saved = word ? await update.mutateAsync({ id: word.id, body }) : await create.mutateAsync(body)
      onSaved(saved, values)
    } catch (error) {
      if (error instanceof ApiError && error.code === 'WORD_DUPLICATED') {
        form.setError('term', { message: m.errors.wordDuplicated }, { shouldFocus: true })
      } else if (error instanceof ApiError && error.code === 'LIMIT_EXCEEDED') {
        setFormError(m.errors.wordLimit(WORD_LIMIT))
      } else if (error instanceof ApiError && error.code === 'NOT_FOUND' && !word) {
        form.setError('categoryId', { message: m.errors.categoryGone }, { shouldFocus: true })
      } else {
        setFormError(errorMessage(error))
      }
    }
  })

  return { form, onSubmit, formError, setFormError, pending: create.isPending || update.isPending }
}
