import { useState } from 'react'

import { ErrorState } from '@/components/shared/ErrorState'
import { sharedMessages } from '@/components/shared/messages'
import { Skeleton } from '@/components/shared/Skeleton'
import { StudyCalendar } from '@/components/shared/StudyCalendar'
import { useStudyCalendar } from '@/features/dashboard/hooks'
import { dashboardMessages } from '@/features/dashboard/messages'

const m = dashboardMessages.calendar

/** Thẻ "Lịch học tập": nạp `GET /dashboard/calendar`, lần đầu không gửi `month` (tháng hiện tại theo người dùng). */
export function DashboardCalendar() {
  const [month, setMonth] = useState<string | null>(null)
  const query = useStudyCalendar(month)

  return (
    <article
      aria-busy={query.isPending || undefined}
      className="rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      {query.isPending && (
        <div className="flex flex-col gap-4">
          <h2 className="font-headline text-title-lg text-on-surface">{m.title}</h2>
          <span className="sr-only">{sharedMessages.loading}</span>
          <Skeleton className="h-56 w-full" />
        </div>
      )}
      {query.isError && (
        <div className="flex flex-col gap-4">
          <h2 className="font-headline text-title-lg text-on-surface">{m.title}</h2>
          <ErrorState error={query.error} onRetry={() => void query.refetch()} />
        </div>
      )}
      {query.isSuccess && (
        <StudyCalendar
          title={m.title}
          month={query.data.month}
          today={query.data.today}
          studiedDates={query.data.studiedDates}
          studiedDays={query.data.studiedDays}
          totalDays={query.data.totalDays}
          onMonthChange={setMonth}
          busy={query.isPlaceholderData}
        />
      )}
    </article>
  )
}
