import { layoutMessages } from '@/app/layout/messages'
import { Page } from '@/app/layout/Page'
import { EmptyState } from '@/components/shared/EmptyState'
import { sharedMessages } from '@/components/shared/messages'
import { useMe } from '@/features/auth/hooks'

/** Trang Tổng quan tạm; Task 28 thay bằng dashboard.html. */
export function DashboardPlaceholder() {
  const me = useMe()
  return (
    <Page title={layoutMessages.dashboardTitle(me.data?.displayName ?? '')}>
      <EmptyState icon="dashboard" title={sharedMessages.underConstruction} />
    </Page>
  )
}

/** Trang tạm cho route v1.0 chưa làm (Thêm / Sửa cấu trúc ngữ pháp: Task 25). */
export function UnderConstructionPage({ title, icon }: { title: string; icon: string }) {
  return (
    <Page title={title}>
      <EmptyState icon={icon} title={sharedMessages.underConstruction} />
    </Page>
  )
}
