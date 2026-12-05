import { Page } from '@/app/layout/Page'
import { useMe } from '@/features/auth/hooks'
import { AppearanceSection } from '@/features/settings/components/AppearanceSection'
import { DangerZone } from '@/features/settings/components/DangerZone'
import { PasswordSection } from '@/features/settings/components/PasswordSection'
import { ProfileSection } from '@/features/settings/components/ProfileSection'
import { settingsMessages as m } from '@/features/settings/messages'

/**
 * Màn Cài đặt (PRD 4.10). Stitch chưa có thiết kế (kiến trúc 9.8 #17): tự dựng theo token, Topbar biến thể
 * "quay lại" như category-create.html. Nằm trong AppShell sau RequireAuth nên `me` đã có dữ liệu.
 */
export function SettingsPage() {
  const me = useMe()
  if (!me.data) {
    return null
  }
  return (
    <Page title={m.title} subtitle={m.subtitle} back={{ to: '/', label: m.back }}>
      <div className="mx-auto flex max-w-3xl flex-col gap-6">
        <ProfileSection me={me.data} />
        <AppearanceSection theme={me.data.theme ?? 'SYSTEM'} />
        <PasswordSection />
        <DangerZone />
      </div>
    </Page>
  )
}
