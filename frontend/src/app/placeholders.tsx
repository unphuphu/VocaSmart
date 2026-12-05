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
