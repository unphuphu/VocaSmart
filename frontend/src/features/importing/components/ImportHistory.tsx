import { useId, useState } from 'react'
import { Link } from 'react-router'

import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { toast } from '@/components/shared/toast'
import type { ImportBatch } from '@/features/importing/api'
import { useImportHistory, useUndoImport } from '@/features/importing/hooks'
import { importMessages as m } from '@/features/importing/messages'
import { errorMessage } from '@/lib/errors'

/** Lịch sử nhập, mới nhất trước; mỗi lần nhập hoàn tác được (PRD 4.11). */
export function ImportHistory() {
  const headingId = useId()
  const query = useImportHistory()

  return (
    <section
      aria-labelledby={headingId}
      className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <h2 id={headingId} className="font-headline text-title-lg text-on-surface">
        {m.history.heading}
      </h2>
      {query.isPending ? (
        <div aria-busy="true" className="flex flex-col gap-3">
          {[0, 1].map((i) => (
            <Skeleton key={i} className="h-14 w-full" />
          ))}
        </div>
      ) : query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : query.data.items.length === 0 ? (
        <p className="font-body text-body-md text-on-surface-variant">{m.history.empty}</p>
      ) : (
        <ul className="flex flex-col divide-y divide-outline-variant/40">
          {query.data.items.map((batch) => (
            <HistoryRow key={batch.id} batch={batch} />
          ))}
        </ul>
      )}
    </section>
  )
}

function HistoryRow({ batch }: { batch: ImportBatch }) {
  const [open, setOpen] = useState(false)
  const undo = useUndoImport()
  const when = new Date(batch.createdAt).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

  return (
    <li className="flex items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
      <div className="flex min-w-0 flex-col gap-0.5">
        {batch.session === null ? (
          <span className="font-label text-label-lg text-on-surface-variant">{m.history.item(null)}</span>
        ) : (
          <Link to={`/lessons/${batch.session}`} className="font-label text-label-lg text-primary hover:underline">
            {m.history.item(batch.session)}
          </Link>
        )}
        <span className="font-body text-label-sm text-on-surface-variant">
          {m.history.counts(batch.wordsCreated, batch.wordsUpdated, batch.grammarCreated)}
        </span>
        <span className="font-body text-label-sm text-on-surface-variant tabular-nums">{when}</span>
      </div>
      <ConfirmDialog
        open={open}
        onOpenChange={setOpen}
        trigger={
          <button
            type="button"
            aria-label={m.history.undoLabel(batch.session, when)}
            className="inline-flex shrink-0 items-center gap-1 rounded-full border border-outline-variant px-3 py-1.5 font-label text-label-sm text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
          >
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              undo
            </span>
            {m.history.undo}
          </button>
        }
        title={m.history.confirmTitle}
        description={m.history.confirmDescription(batch.wordsCreated, batch.grammarCreated)}
        confirmLabel={m.history.confirm}
        destructive
        pending={undo.isPending}
        onConfirm={() =>
          undo.mutate(batch.id, {
            onSuccess: (result) => {
              setOpen(false)
              toast(m.history.undone(result.deletedWords, result.deletedGrammar))
            },
            onError: (error) => {
              setOpen(false)
              toast(errorMessage(error))
            },
          })
        }
      />
    </li>
  )
}
