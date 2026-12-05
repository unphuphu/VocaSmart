import { useQueryClient } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import type { GrammarStatus, GrammarTopic } from '@/features/grammar/api'
import { GrammarLesson } from '@/features/grammar/components/GrammarLesson'
import { GrammarStatusBadge } from '@/features/grammar/components/GrammarStatusBadge'
import {
  grammarKeys,
  useDeleteGrammarTopic,
  useGrammarTopic,
  useUpdateGrammarProgress,
} from '@/features/grammar/hooks'
import { grammarMessages } from '@/features/grammar/messages'
import { listPath as tabPath } from '@/features/grammar/tabs'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const m = grammarMessages.detail
const STATUSES: GrammarStatus[] = ['NOT_STARTED', 'REVIEWING', 'LEARNED']

const listPath = (topic: GrammarTopic | undefined) => (topic ? tabPath(topic.kind) : '/grammar')

const secondaryButton =
  'inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2.5 text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'

/**
 * Chi tiết `/grammar/:id` (grammar-detail.html). Mọi trường lấy từ API theo `id`, không truyền qua địa chỉ trang.
 * Ba nút trạng thái lưu ngay; *Sửa* / *Xóa* chỉ có ở cấu trúc cá nhân (PRD 4.5, kiến trúc mục 9.8 dòng 8).
 * Thì hệ thống có thêm *Bài học chi tiết* (`details`, kiến trúc mục 7.4).
 */
export function GrammarDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const query = useGrammarTopic(id)
  const topic = query.data
  const notFound = query.error instanceof ApiError && query.error.status === 404

  return (
    <Page
      title={m.title}
      subtitle={m.subtitle}
      back={{ to: listPath(topic), label: m.back }}
      actions={
        topic?.kind === 'CUSTOM' ? (
          <CustomActions
            topic={topic}
            onDeleted={() => {
              // Rời trang trước rồi mới bỏ cache, để trang không kịp tải lại và hiện 404 thoáng qua.
              void navigate(listPath(topic), { replace: true })
              queryClient.removeQueries({ queryKey: grammarKeys.detail(topic.id) })
            }}
          />
        ) : undefined
      }
    >
      <div className="mx-auto max-w-4xl">
        {query.isPending ? (
          <DetailSkeleton />
        ) : notFound ? (
          <EmptyState
            icon="search_off"
            title={m.notFoundTitle}
            description={m.notFoundDescription}
            action={
              <Link to="/grammar" className={secondaryButton}>
                <span className="font-label text-label-lg">{m.backToList}</span>
              </Link>
            }
          />
        ) : query.isError ? (
          <ErrorState error={query.error} onRetry={() => void query.refetch()} />
        ) : (
          <TopicDetail topic={query.data} />
        )}
      </div>
    </Page>
  )
}

function TopicDetail({ topic }: { topic: GrammarTopic }) {
  const progress = useUpdateGrammarProgress(topic.id)

  return (
    <article className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-col gap-2">
          <span className="font-label text-label-sm text-on-surface-variant">{m.kindLabel}</span>
          <div>
            <span className="inline-flex items-center rounded-full bg-secondary-container px-3.5 py-1 font-label text-label-sm text-on-secondary-container">
              {grammarMessages.kind[topic.kind]}
            </span>
          </div>
        </div>
        <div className="flex flex-col items-end gap-2">
          <span className="font-label text-label-sm text-on-surface-variant">{m.statusLabel}</span>
          <GrammarStatusBadge status={topic.status} size="md" />
        </div>
      </div>

      <div className="flex flex-col gap-1.5 border-b border-outline-variant/50 pb-5">
        <span className="font-label text-label-sm text-on-surface-variant">{m.titleLabel}</span>
        <h2 className="font-headline text-headline-lg break-words text-on-surface">{topic.title}</h2>
      </div>

      <Field label={m.formulaLabel}>
        <div className="rounded-md border border-outline-variant/50 bg-surface-container-low px-4 py-3.5">
          <span lang="en" className="font-mono text-mono-md break-words text-primary">
            {topic.formula}
          </span>
        </div>
      </Field>

      <Field label={m.descriptionLabel}>
        <div className="rounded-md border border-outline-variant/50 bg-surface-container-lowest px-4 py-3.5">
          <p className="font-body text-body-lg text-pretty whitespace-pre-line break-words text-on-surface">
            {topic.description}
          </p>
        </div>
      </Field>

      <Field label={m.exampleLabel}>
        <div className="flex flex-col gap-1 rounded-md border border-outline-variant/50 bg-surface-container-low/60 px-4 py-3.5">
          {topic.exampleVi ? (
            <>
              <p lang="en" className="font-body text-body-lg break-words text-on-surface">
                {grammarMessages.quoted(topic.exampleEn)}
              </p>
              <p className="font-body text-body-lg break-words text-on-surface">({topic.exampleVi})</p>
            </>
          ) : (
            // Không tách được nghĩa tiếng Việt: hiện nguyên văn ví dụ, giữ xuống dòng.
            <p className="font-body text-body-lg whitespace-pre-line break-words text-on-surface">{topic.example}</p>
          )}
        </div>
      </Field>

      <GrammarLesson details={topic.details} />

      <footer className="flex flex-wrap items-center justify-between gap-4 border-t border-outline-variant/50 pt-4">
        <div className="flex flex-col gap-2">
          <div role="group" aria-label={m.updateStatusGroup} className="flex flex-wrap items-center gap-2">
            <span aria-hidden="true" className="mr-1 font-label text-label-sm text-on-surface-variant">
              {m.updateStatus}
            </span>
            {STATUSES.map((status) => {
              const selected = status === topic.status
              return (
                <button
                  key={status}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => {
                    if (!selected) progress.mutate(status)
                  }}
                  className={
                    selected
                      ? 'inline-flex items-center gap-1.5 rounded-full bg-primary px-4 py-2 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
                      : 'inline-flex items-center gap-1.5 rounded-full border border-outline-variant/70 bg-surface-container-low px-4 py-2 text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
                  }
                >
                  {selected && (
                    <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                      check
                    </span>
                  )}
                  <span className="font-label text-label-sm">{grammarMessages.status[status]}</span>
                </button>
              )
            })}
          </div>
          {progress.isError && (
            <p role="alert" className="font-body text-body-md text-error">
              {m.statusError} {errorMessage(progress.error)}
            </p>
          )}
        </div>
        <Link to={listPath(topic)} className={secondaryButton}>
          <span className="font-label text-label-lg">{m.backToList}</span>
        </Link>
      </footer>
    </article>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-2">
      <h3 className="font-label text-label-lg text-on-surface">{label}</h3>
      {children}
    </section>
  )
}

function CustomActions({ topic, onDeleted }: { topic: GrammarTopic; onDeleted: () => void }) {
  const [deleteOpen, setDeleteOpen] = useState(false)
  const deleteMutation = useDeleteGrammarTopic()

  return (
    <>
      <Link to={`/grammar/${topic.id}/edit`} aria-label={m.editLabel(topic.title)} className={secondaryButton}>
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          edit
        </span>
        <span className="font-label text-label-lg">{m.edit}</span>
      </Link>
      <ConfirmDialog
        open={deleteOpen}
        onOpenChange={(open) => {
          setDeleteOpen(open)
          if (!open) deleteMutation.reset()
        }}
        trigger={
          <button
            type="button"
            aria-label={m.deleteLabel(topic.title)}
            className="inline-flex items-center justify-center gap-2 rounded-full border border-error/40 bg-surface-container-lowest px-5 py-2.5 text-error transition-colors duration-state-change hover:bg-error-container/40 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-error"
          >
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              delete
            </span>
            <span className="font-label text-label-lg">{m.delete}</span>
          </button>
        }
        title={m.deleteTitle}
        description={
          <>
            {m.deleteDescription(topic.title)}
            {deleteMutation.isError && (
              <span role="alert" className="mt-2 block text-error">
                {errorMessage(deleteMutation.error)}
              </span>
            )}
          </>
        }
        confirmLabel={m.deleteConfirm}
        destructive
        pending={deleteMutation.isPending}
        onConfirm={() => deleteMutation.mutate(topic.id, { onSuccess: onDeleted })}
      />
    </>
  )
}

function DetailSkeleton() {
  return (
    <div
      aria-busy="true"
      className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-xs"
    >
      <span className="sr-only">{m.loading}</span>
      <div className="flex justify-between">
        <Skeleton className="h-12 w-40" />
        <Skeleton className="h-12 w-24" />
      </div>
      <Skeleton className="h-10 w-2/3" />
      <Skeleton className="h-14 w-full" />
      <Skeleton className="h-20 w-full" />
      <Skeleton className="h-20 w-full" />
    </div>
  )
}
