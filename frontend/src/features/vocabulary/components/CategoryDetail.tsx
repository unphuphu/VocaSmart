import { useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { sharedMessages } from '@/components/shared/messages'
import type { CategorySummary } from '@/features/vocabulary/api'
import { CategoryFormDialog } from '@/features/vocabulary/components/CategoryFormDialog'
import { useCategory, useDeleteCategory } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const iconButton =
  'inline-flex size-10 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low'

/** Cột phải của categories.html: thông tin danh mục đang chọn. Danh sách từ được thêm ở Task 13. */
export function CategoryDetail({ categoryId }: { categoryId: string }) {
  const query = useCategory(categoryId)

  if (query.isPending) {
    return (
      <article
        aria-busy="true"
        className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-sm"
      >
        <span className="sr-only">{sharedMessages.loading}</span>
        <Skeleton className="h-8 w-1/2" />
        <Skeleton className="h-5 w-1/3" />
        <Skeleton className="h-32 w-full" />
      </article>
    )
  }
  if (query.isError) {
    if (query.error instanceof ApiError && query.error.status === 404) {
      return (
        <EmptyState
          icon="folder_off"
          title={m.detail.notFound}
          action={
            <Link to="/categories" className="font-label text-label-lg text-primary underline-offset-4 hover:underline">
              {m.detail.backToList}
            </Link>
          }
        />
      )
    }
    return <ErrorState error={query.error} onRetry={() => void query.refetch()} />
  }
  return <CategoryCard category={query.data} />
}

function CategoryCard({ category }: { category: CategorySummary }) {
  const navigate = useNavigate()
  const deleteMutation = useDeleteCategory()
  const [editOpen, setEditOpen] = useState(false)
  const [deleteOpen, setDeleteOpen] = useState(false)

  const meta =
    category.wordCount > 0 && category.dueCount === 0 && category.completedToday
      ? m.detail.metaCompleted(category.wordCount)
      : m.detail.meta(category.wordCount, category.dueCount)

  const confirmDelete = () =>
    deleteMutation.mutate(category.id, {
      onSuccess: () => {
        setDeleteOpen(false)
        void navigate('/categories', { replace: true })
      },
    })

  return (
    <article
      aria-labelledby="active-category-title"
      className="flex flex-col gap-5 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-sm"
    >
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-outline-variant/50 pb-4">
        <div className="flex min-w-0 flex-col gap-1">
          <h2 id="active-category-title" className="font-headline text-headline-md break-words text-on-surface">
            {category.name}
          </h2>
          <p className="font-body text-body-md text-on-surface-variant">{meta}</p>
          {category.description && (
            <p className="font-body text-body-md text-pretty text-on-surface">{category.description}</p>
          )}
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            aria-label={m.detail.edit(category.name)}
            onClick={() => setEditOpen(true)}
            className={iconButton}
          >
            <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
              edit
            </span>
          </button>
          <ConfirmDialog
            open={deleteOpen}
            onOpenChange={(open) => {
              setDeleteOpen(open)
              if (!open) deleteMutation.reset()
            }}
            trigger={
              <button type="button" aria-label={m.detail.delete(category.name)} className={iconButton}>
                <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                  delete
                </span>
              </button>
            }
            title={m.detail.deleteTitle}
            description={
              <>
                {m.detail.deleteDescription(category.name, category.wordCount)}
                {deleteMutation.isError && (
                  <span role="alert" className="mt-2 block text-error">
                    {errorMessage(deleteMutation.error)}
                  </span>
                )}
              </>
            }
            confirmLabel={m.detail.deleteConfirm}
            destructive
            pending={deleteMutation.isPending}
            onConfirm={confirmDelete}
          />
          {category.wordCount > 0 ? (
            <Link
              to={`/review?mode=category&categoryId=${category.id}`}
              className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2 text-on-primary shadow-sm transition-colors duration-state-change hover:bg-primary-container"
            >
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                style
              </span>
              <span className="font-label text-label-lg">{m.detail.review}</span>
            </Link>
          ) : (
            <button
              type="button"
              disabled
              title={m.detail.reviewDisabled}
              className="inline-flex cursor-not-allowed items-center justify-center gap-2 rounded-full bg-primary px-5 py-2 text-on-primary opacity-50"
            >
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                style
              </span>
              <span className="font-label text-label-lg">{m.detail.review}</span>
            </button>
          )}
        </div>
      </header>
      {category.wordCount === 0 ? (
        <EmptyState icon="note_add" title={m.detail.wordsEmptyTitle} description={m.detail.wordsEmptyDescription} />
      ) : (
        <EmptyState
          icon="list_alt"
          title={m.detail.wordsComingTitle}
          description={m.detail.wordsComingDescription(category.wordCount)}
        />
      )}
      <CategoryFormDialog
        open={editOpen}
        onOpenChange={setEditOpen}
        category={category}
        onSaved={() => setEditOpen(false)}
      />
    </article>
  )
}
