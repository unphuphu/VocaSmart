import { NavLink, useNavigate } from 'react-router'

import { layoutMessages as m } from '@/app/layout/messages'
import { isFeatureEnabled, NAV_ITEMS } from '@/app/layout/navItems'
import type { Me } from '@/features/auth/api'
import { useLogout } from '@/features/auth/hooks'
import { cn } from '@/lib/utils'

const itemBase =
  'flex items-center gap-3 rounded-md px-3.5 py-2.5 transition-colors duration-state-change'

/**
 * Sidebar 240px theo dashboard.html (Stitch 256px; lề ngang p-6 ⇒ px-4 để tên mục không xuống dòng).
 * Mục v1.1 khi tắt hiện "Sắp ra mắt" và không bấm được.
 */
export function Sidebar({ me }: { me: Me }) {
  const logout = useLogout()
  const navigate = useNavigate()

  const onLogout = () =>
    logout.mutate(undefined, { onSettled: () => void navigate('/login', { replace: true }) })

  return (
    // Cột ngoài kéo dài theo chiều cao trang (nền và viền phải liền tới cuối trang dài, như `min-h-screen` của Stitch);
    // phần nội dung bên trong dính ở đầu khung nhìn khi cuộn.
    <div className="w-sidebar shrink-0 border-r border-outline-variant/60 bg-surface-container-lowest">
      <aside className="sticky top-0 flex h-screen flex-col justify-between overflow-y-auto px-4 py-6">
        <div className="flex flex-col gap-8">
          <NavLink to="/" className="flex items-center gap-3 rounded-md" aria-label={m.home}>
            <span className="inline-flex size-9 items-center justify-center rounded-md bg-primary text-on-primary">
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                auto_stories
              </span>
            </span>
            <span className="font-headline text-title-lg text-on-surface">Voca Smart</span>
          </NavLink>

          <nav aria-label={m.mainNav} className="flex flex-col gap-1.5">
            {NAV_ITEMS.map((item) => {
              if (item.feature && !isFeatureEnabled(me, item.feature)) {
                return (
                  <span
                    key={item.to}
                    aria-disabled="true"
                    className={cn(itemBase, 'cursor-not-allowed text-on-surface-variant/70')}
                  >
                    <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                      {item.icon}
                    </span>
                    {/* Nhãn "Sắp ra mắt" nằm dưới tên mục: đặt cùng hàng thì Sidebar 240px không đủ chỗ (UI-05). */}
                    <span className="flex min-w-0 flex-1 flex-col items-start gap-1">
                      <span className="font-label text-label-lg">{item.label}</span>
                      <span className="rounded-full bg-surface-container-high px-2 py-0.5 font-label text-label-sm whitespace-nowrap">
                        {m.comingSoon}
                      </span>
                    </span>
                  </span>
                )
              }
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/'}
                  className={({ isActive }) =>
                    cn(
                      itemBase,
                      isActive
                        ? 'bg-secondary-container text-on-secondary-container'
                        : 'text-on-surface-variant hover:bg-surface-container-low hover:text-on-surface',
                    )
                  }
                >
                  {({ isActive }) => (
                    <>
                      <span
                        className={cn('material-symbols-outlined text-[20px]', isActive && 'icon-filled')}
                        aria-hidden="true"
                      >
                        {item.icon}
                      </span>
                      <span className="font-label text-label-lg">{item.label}</span>
                    </>
                  )}
                </NavLink>
              )
            })}
          </nav>
        </div>

        <div className="flex flex-col gap-3 border-t border-outline-variant/50 pt-4">
          {/* Lối vào Cài đặt (kiến trúc 9.2): ngoài `nav` chính vì không thuộc 7 mục của dashboard.html. */}
          <NavLink
            to="/settings"
            className={({ isActive }) =>
              cn(
                itemBase,
                isActive
                  ? 'bg-secondary-container text-on-secondary-container'
                  : 'text-on-surface-variant hover:bg-surface-container-low hover:text-on-surface',
              )
            }
          >
            {({ isActive }) => (
              <>
                <span
                  className={cn('material-symbols-outlined text-[20px]', isActive && 'icon-filled')}
                  aria-hidden="true"
                >
                  settings
                </span>
                <span className="font-label text-label-lg">{m.settings}</span>
              </>
            )}
          </NavLink>
          <div className="flex items-center gap-3 pt-2">
            <div
              className="flex size-10 shrink-0 items-center justify-center rounded-full bg-secondary-container font-headline text-title-md text-on-secondary-container"
              aria-hidden="true"
            >
              {me.initials}
            </div>
            <div className="flex min-w-0 flex-1 flex-col">
              <span className="truncate font-title text-label-lg text-on-surface">{me.displayName}</span>
              <span className="font-body text-label-sm text-on-surface-variant">{m.dailyGoal(me.dailyGoal ?? 25)}</span>
            </div>
            <button
              type="button"
              onClick={onLogout}
              disabled={logout.isPending}
              aria-label={m.logout}
              title={m.logout}
              className="inline-flex size-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low hover:text-on-surface disabled:opacity-60"
            >
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                logout
              </span>
            </button>
          </div>
        </div>
      </aside>
    </div>
  )
}
