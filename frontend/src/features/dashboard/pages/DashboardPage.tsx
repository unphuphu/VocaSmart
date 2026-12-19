import { layoutMessages } from '@/app/layout/messages'
import { Page } from '@/app/layout/Page'
import { AddWordLink } from '@/app/layout/AddWordLink'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import { useMe } from '@/features/auth/hooks'
import { DashboardCalendar } from '@/features/dashboard/components/DashboardCalendar'
import { DashboardCategories } from '@/features/dashboard/components/DashboardCategories'
import { DashboardRoadmap } from '@/features/dashboard/components/DashboardRoadmap'
import { ReviewCard } from '@/features/dashboard/components/ReviewCard'
import { SkillModules } from '@/features/dashboard/components/SkillModules'
import { TodayPlan } from '@/features/dashboard/components/TodayPlan'
import { useDashboard } from '@/features/dashboard/hooks'
import { dashboardMessages as m } from '@/features/dashboard/messages'

/**
 * Chuyển từ `.stitch/designs/dashboard.html` (PRD 4.2, kiến trúc 7.6): lời chào và ngày, thẻ Hôm nay học gì (Q63, không
 * có trong Stitch), khối Kiểm tra từ mới, Luyện
 * tập kỹ năng (8 cột); Danh mục từ mới và Lịch học tập (4 cột). Mọi số lấy từ `GET /dashboard` và
 * `GET /dashboard/calendar`, không dùng số mẫu của Stitch. Streak nằm ở Topbar (`/auth/me`).
 */
export function DashboardPage() {
  const me = useMe()
  const query = useDashboard()
  const data = query.data

  const title = data ? m.greeting(data.displayName, data.dueToday) : layoutMessages.dashboardTitle(me.data?.displayName ?? '')
  const subtitle = data ? m.subtitle(m.date(data.today)) : undefined

  return (
    <Page title={title} subtitle={subtitle} actions={<AddWordLink />}>
      {query.isError ? (
        <ErrorState error={query.error} onRetry={() => void query.refetch()} />
      ) : (
        <div className="grid grid-cols-12 items-start gap-6">
          {!data && (
            <p role="status" className="sr-only">
              {m.loading}
            </p>
          )}
          <div className="col-span-8 flex flex-col gap-6">
            {data ? (
              <>
                <TodayPlan data={data} />
                <ReviewCard data={data} />
                <SkillModules grammar={data.grammar} />
              </>
            ) : (
              <LoadingBlock heights={['h-96', 'h-72']} />
            )}
          </div>
          <div className="col-span-4 flex flex-col gap-6">
            <DashboardRoadmap />
            {data ? <DashboardCategories categories={data.categories} /> : <LoadingBlock heights={['h-80']} />}
            <DashboardCalendar />
          </div>
        </div>
      )}
    </Page>
  )
}

function LoadingBlock({ heights }: { heights: string[] }) {
  return (
    <div aria-busy="true" className="flex flex-col gap-6">
      {heights.map((height, index) => (
        <Skeleton key={index} className={`${height} w-full rounded-lg`} />
      ))}
    </div>
  )
}
