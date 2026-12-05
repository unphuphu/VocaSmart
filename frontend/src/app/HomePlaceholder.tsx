import { useNavigate } from 'react-router'

import { BrandMark } from '@/app/BrandMark'
import { useLogout, useMe } from '@/features/auth/hooks'
import { authMessages as m } from '@/features/auth/messages'

/**
 * Trang tạm sau khi đăng nhập, để thử luồng xác thực. Task 9 thay bằng AppShell, Task 26 bằng Tổng quan
 * (dashboard.html).
 */
export function HomePlaceholder() {
  const me = useMe()
  const logout = useLogout()
  const navigate = useNavigate()

  const onLogout = () =>
    logout.mutate(undefined, { onSettled: () => void navigate('/login', { replace: true }) })

  return (
    <main className="flex min-h-screen items-center justify-center bg-surface-container-low p-page-margin">
      <section className="flex w-full max-w-md flex-col gap-6 rounded-lg border border-outline-variant/60 bg-surface-container-lowest p-8 shadow-sm">
        <BrandMark />
        <h1 className="font-headline text-headline-md text-on-surface">
          {m.home.greeting(me.data?.displayName ?? '')}
        </h1>
        <p className="text-body-md text-on-surface-variant">{m.home.placeholder}</p>
        <button
          type="button"
          onClick={onLogout}
          disabled={logout.isPending}
          className="self-start rounded-full border border-outline-variant px-5 py-2 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-surface-container-low disabled:opacity-60"
        >
          {m.home.logout}
        </button>
      </section>
    </main>
  )
}
