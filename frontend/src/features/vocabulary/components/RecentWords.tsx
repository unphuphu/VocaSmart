import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { useRecentWords } from '@/features/vocabulary/hooks'
import { vocabularyMessages as m } from '@/features/vocabulary/messages'
import { addedAgo } from '@/features/vocabulary/relativeTime'
import { cn } from '@/lib/utils'

/** Mục "Vừa thêm gần đây" (word-create.html), dữ liệu thật từ `GET /words/recent`. */
export function RecentWords() {
  const query = useRecentWords()

  return (
    <article
      aria-labelledby="recent-words-heading"
      className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-sm"
    >
      <header className="flex items-center justify-between gap-2">
        <h2 id="recent-words-heading" className="font-headline text-title-lg text-on-surface">
          {m.wordForm.recentTitle}
        </h2>
        {query.isSuccess && (
          <span className="font-mono text-mono-md text-on-surface-variant tabular-nums">
            {m.wordForm.recentCount(query.data.length)}
          </span>
        )}
      </header>
      {query.isPending && (
        <div aria-busy="true" className="flex flex-col gap-3">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
        </div>
      )}
      {query.isError && <ErrorState error={query.error} onRetry={() => void query.refetch()} />}
      {query.isSuccess && query.data.length === 0 && (
        <p className="text-body-md text-on-surface-variant">{m.wordForm.recentEmpty}</p>
      )}
      {query.isSuccess && query.data.length > 0 && (
        <ul className="flex flex-col divide-y divide-outline-variant/40">
          {query.data.map((word) => {
            const ago = addedAgo(word.createdAt)
            return (
              <li key={word.id} className="flex items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="flex min-w-0 flex-col gap-0.5">
                  <span lang="en" className="truncate font-title text-title-md text-on-surface">
                    {word.term}
                  </span>
                  <span className="truncate font-body text-label-sm text-on-surface-variant">
                    {word.meaning} • {word.categoryName}
                  </span>
                </div>
                <span
                  className={cn(
                    'shrink-0 font-mono text-label-sm',
                    ago === m.wordForm.justNow ? 'text-primary' : 'text-on-surface-variant',
                  )}
                >
                  {ago}
                </span>
              </li>
            )
          })}
        </ul>
      )}
    </article>
  )
}
