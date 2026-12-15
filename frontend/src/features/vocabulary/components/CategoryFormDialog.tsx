import * as Dialog from '@radix-ui/react-dialog'
import { useRef } from 'react'

import { FormAlert } from '@/components/form/FormAlert'
import { TextAreaField } from '@/components/form/TextAreaField'
import { TextField } from '@/components/form/TextField'
import type { CategorySummary } from '@/features/vocabulary/api'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { CATEGORY_NAME_MAX } from '@/features/vocabulary/schemas'
import { useCategoryForm } from '@/features/vocabulary/useCategoryForm'

interface CategoryFormDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Có ⇒ hộp thoại sửa; không có ⇒ hộp thoại tạo. Cả hai cùng một giao diện: tên + mô tả. */
  category?: CategorySummary
  onSaved: (category: CategorySummary) => void
}

/**
 * Hộp thoại tạo / sửa danh mục, là giao diện duy nhất để tạo danh mục (`/categories/new` mở chính hộp thoại này). Nội dung chỉ dựng khi mở để form luôn bắt đầu từ giá trị mới.
 * Hộp thoại mở bằng state (không có `Dialog.Trigger`) nên tự nhớ phần tử đang focus lúc mở và trả focus về đó khi đóng
 * (kiến trúc mục 9.4).
 */
export function CategoryFormDialog({ open, onOpenChange, category, onSaved }: CategoryFormDialogProps) {
  const returnFocus = useRef<HTMLElement | null>(null)
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 z-40 bg-inverse-surface/50" />
        <Dialog.Content
          aria-describedby={undefined}
          onOpenAutoFocus={() => {
            returnFocus.current = document.activeElement instanceof HTMLElement ? document.activeElement : null
          }}
          onCloseAutoFocus={(event) => {
            const target = returnFocus.current
            returnFocus.current = null
            if (target?.isConnected) {
              event.preventDefault()
              target.focus()
            }
          }}
          className="fixed top-1/2 left-1/2 z-50 flex w-full max-w-md -translate-x-1/2 -translate-y-1/2 flex-col gap-5 rounded-lg border border-outline-variant bg-surface-container-lowest p-6 shadow-md"
        >
          <header className="flex items-center justify-between gap-2">
            <Dialog.Title className="font-headline text-headline-md text-on-surface">
              {category ? m.form.editTitle : m.categories.create}
            </Dialog.Title>
            <Dialog.Close
              aria-label={m.form.close}
              className="inline-flex size-9 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low"
            >
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                close
              </span>
            </Dialog.Close>
          </header>
          {open && <DialogForm category={category} onSaved={onSaved} />}
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

function DialogForm({ category, onSaved }: Pick<CategoryFormDialogProps, 'category' | 'onSaved'>) {
  const { form, onSubmit, formError, pending } = useCategoryForm({ category, onSaved })
  const {
    register,
    watch,
    formState: { errors },
  } = form
  const nameLength = watch('name').length

  return (
    <form noValidate onSubmit={onSubmit} className="flex flex-col gap-4">
      {formError && <FormAlert message={formError} />}
      <TextField
        id="category-dialog-name"
        label={m.form.name}
        placeholder={m.form.quickNamePlaceholder}
        autoComplete="off"
        maxLength={CATEGORY_NAME_MAX}
        counter={m.form.nameCounter(nameLength, CATEGORY_NAME_MAX)}
        error={errors.name?.message}
        {...register('name')}
      />
      <TextAreaField
        id="category-dialog-description"
        label={m.form.description}
        placeholder={m.form.descriptionPlaceholder}
        rows={3}
        error={errors.description?.message}
        {...register('description')}
      />
      <div className="flex items-center justify-end gap-3 pt-2">
        <Dialog.Close className="rounded-full border border-outline-variant px-5 py-2 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low">
          {m.form.cancel}
        </Dialog.Close>
        <button
          type="submit"
          disabled={pending}
          aria-busy={pending || undefined}
          className="rounded-full bg-primary px-6 py-2 font-label text-label-lg text-on-primary transition-colors duration-state-change hover:bg-primary-container disabled:opacity-70"
        >
          {pending ? m.form.pending : category ? m.form.submitUpdate : m.form.submitCreate}
        </button>
      </div>
    </form>
  )
}
