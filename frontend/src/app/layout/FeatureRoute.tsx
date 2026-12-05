import { Outlet } from 'react-router'

import { Page } from '@/app/layout/Page'
import { isFeatureEnabled, NAV_ITEMS, type FeatureKey } from '@/app/layout/navItems'
import { ComingSoon } from '@/components/shared/ComingSoon'
import { useMe } from '@/features/auth/hooks'

/** Chặn route v1.1 khi tính năng tắt (kiến trúc mục 9.2): hiện "Sắp ra mắt" thay cho màn hình. */
export function FeatureRoute({ feature }: { feature: FeatureKey }) {
  const me = useMe()
  if (isFeatureEnabled(me.data, feature)) {
    return <Outlet />
  }
  const item = NAV_ITEMS.find((nav) => nav.feature === feature)
  return (
    <Page title={item?.label ?? ''}>
      <ComingSoon icon={item?.icon} />
    </Page>
  )
}
