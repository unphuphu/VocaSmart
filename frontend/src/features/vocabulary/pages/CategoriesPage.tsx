import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { AddWordLink } from '@/app/layout/AddWordLink'
import { ChipGroup } from '@/components/shared/ChipGroup'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { toast } from '@/components/shared/toast'
import type { CategoryFilter } from '@/features/vocabulary/api'
import { CategoryDetail } from '@/features/vocabulary/components/CategoryDetail'
import { CategoryFormDialog } from '@/features/vocabulary/components/CategoryFormDialog'
import { CategoryListItem } from '@/features/vocabulary/components/CategoryListItem'
import { WordSearch } from '@/features/vocabulary/components/WordSearch'
import { useCategories } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'

const FILTERS: CategoryFilter[] = ['ALL', 'DUE_TODAY', 'MASTERED']

interface CategoriesPageProps {
  /** Route `/categories/new`: mở sẵn hộp thoại tạo danh mục (cùng giao diện với hộp thoại sửa). */
  create?: boolean
}

/**
 * Chuyển từ `.stitch/designs/categories.html`: chip lọc, danh sách danh mục (4 cột) và chi tiết danh mục đang chọn
 * (8 cột). Route `/categories/:id?`: không có `id` thì chọn danh mục đầu tiên của danh sách.
 */
export function CategoriesPage({ create = false }: CategoriesPageProps) {
  const { id } = useParams()
  const navigate = useNavigate()
  const [filter, setFilter] = useState<CategoryFilter>('ALL')
  const [createOpen, setCreateOpen] = useState(false)
  const query = useCategories(filter)

  const selectedId = id ?? query.data?.items[0]?.id
  const counts = query.data?.counts
  const chipCounts: Record<CategoryFilter, number | undefined> = {
    ALL: counts?.all,
    DUE_TODAY: counts?.dueToday,
    MASTERED: counts?.mastered,
  }

  return (
    <Page
      title={m.categories.title}
      subtitle={m.categories.subtitle}
      search={<WordSearch />}
      actions={<AddWordLink categoryId={selectedId} />}
    >
      <div className="flex flex-col gap-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <ChipGroup
            label={m.categories.filterLabel}
            value={filter}
            onChange={setFilter}
            options={FILTERS.map((value) => ({
              value,
              label: m.categories.filters[value],
              count: chipCounts[value],
            }))}
          />
          <button
            type="button"
            onClick={() => setCreateOpen(true)}
            className="inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2 text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              create_new_folder
            </span>
            <span className="font-label text-label-lg">{m.categories.create}</span>
          </button>
        </div>

        {query.isPending && <ListSkeleton />}
        {query.isError && <ErrorState error={query.error} onRetry={() => void query.refetch()} />}
        {query.isSuccess && query.data.counts.all === 0 && !id && (
          <EmptyState
            icon="create_new_folder"
            title={m.categories.emptyTitle}
            description={m.categories.emptyDescription}
            action={
              <Link
                to="/categories/new"
                className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2.5 font-label text-label-lg text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container"
              >
                {m.categories.emptyAction}
              </Link>
            }
          />
        )}
        {query.isSuccess && (query.data.counts.all > 0 || id) && (
          <div className="grid grid-cols-12 items-start gap-6">
            <section aria-labelledby="categories-heading" className="col-span-4 flex flex-col gap-3">
              <h2 id="categories-heading" className="font-headline text-title-lg text-on-surface">
                {m.categories.heading(query.data.items.length)}
              </h2>
              {query.data.items.length === 0 ? (
                <p className="rounded-lg border border-dashed border-outline-variant px-4 py-6 text-center text-body-md text-on-surface-variant">
                  {m.categories.emptyFilter[filter]}
                </p>
              ) : (
                <ul className="flex flex-col gap-3">
                  {query.data.items.map((category) => (
                    <li key={category.id} className="flex flex-col">
                      <CategoryListItem category={category} selected={category.id === selectedId} />
                    </li>
                  ))}
                </ul>
              )}
            </section>
            <section aria-label={m.detail.selectPrompt} className="col-span-8">
              {selectedId ? (
                <CategoryDetail key={selectedId} categoryId={selectedId} />
              ) : (
                <p className="rounded-lg border border-dashed border-outline-variant px-4 py-12 text-center text-body-md text-on-surface-variant">
                  {m.detail.selectPrompt}
                </p>
              )}
            </section>
          </div>
        )}
      </div>
      <CategoryFormDialog
        open={create || createOpen}
        onOpenChange={(open) => {
          setCreateOpen(open)
          if (!open && create) void navigate('/categories', { replace: true })
        }}
        onSaved={(category) => {
          setCreateOpen(false)
          toast(m.form.created)
          void navigate(`/categories/${category.id}`, { replace: create })
        }}
      />
    </Page>
  )
}

function ListSkeleton() {
  return (
    <div aria-busy="true" className="grid grid-cols-12 gap-6">
      <span className="sr-only">{m.categories.loading}</span>
      <div className="col-span-4 flex flex-col gap-3">
        <Skeleton className="h-7 w-40" />
        <Skeleton className="h-20 w-full" />
        <Skeleton className="h-20 w-full" />
        <Skeleton className="h-20 w-full" />
      </div>
      <Skeleton className="col-span-8 h-64" />
    </div>
  )
}
