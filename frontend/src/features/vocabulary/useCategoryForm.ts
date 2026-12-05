import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'

import type { CategoryRequest, CategorySummary } from '@/features/vocabulary/api'
import { useCreateCategory, useUpdateCategory } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { CATEGORY_LIMIT, categorySchema, type CategoryInput, type CategoryValues } from '@/features/vocabulary/schemas'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

interface Options {
  /** Có danh mục ⇒ sửa; không có ⇒ tạo mới. */
  category?: CategorySummary
  onSaved: (category: CategorySummary) => void
}

/**
 * Form tạo / sửa danh mục dùng chung cho trang Tạo danh mục và hộp thoại tạo nhanh, sửa. Lỗi của backend được đưa về
 * đúng ô (trùng tên) hoặc thông báo chung (vượt hạn mức, mất mạng).
 */
export function useCategoryForm({ category, onSaved }: Options) {
  const create = useCreateCategory()
  const update = useUpdateCategory()
  const [formError, setFormError] = useState<string | null>(null)

  const form = useForm<CategoryInput, unknown, CategoryValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: { name: category?.name ?? '', description: category?.description ?? '' },
  })

  const onSubmit = form.handleSubmit(async (values) => {
    setFormError(null)
    const body: CategoryRequest = { name: values.name, description: values.description || undefined }
    try {
      const saved = category ? await update.mutateAsync({ id: category.id, body }) : await create.mutateAsync(body)
      onSaved(saved)
    } catch (error) {
      if (error instanceof ApiError && error.code === 'CATEGORY_NAME_DUPLICATED') {
        form.setError('name', { message: m.errors.nameDuplicated }, { shouldFocus: true })
      } else if (error instanceof ApiError && error.code === 'LIMIT_EXCEEDED') {
        setFormError(m.form.limitExceeded(CATEGORY_LIMIT))
      } else {
        setFormError(errorMessage(error))
      }
    }
  })

  return { form, onSubmit, formError, pending: create.isPending || update.isPending }
}
