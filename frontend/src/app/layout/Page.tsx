import type { ReactNode } from 'react'
import { Link } from 'react-router'

import { layoutMessages as m } from '@/app/layout/messages'
import { StreakBadge } from '@/app/layout/StreakBadge'
import { GlobalSearch } from '@/app/layout/GlobalSearch'

export interface BackLink {
  to: string
  /** Tên trang đích, dùng cho nhãn "Quay lại …". */
  label: string
}

interface PageProps {
  title: string
  subtitle?: string
  /** Có `back` ⇒ Topbar biến thể "quay lại" (category-create.html); không có ⇒ biến thể đầy đủ (dashboard.html). */
  back?: BackLink
  /**
   * Ô tìm ở Topbar. Mặc định là tìm kiếm toàn cục; trang Ngữ pháp và Quản lý danh mục truyền ô lọc riêng
   * (kiến trúc mục 5.6).
   */
  search?: ReactNode
  /** Vùng bên phải Topbar, sau streak: nút thêm nhanh (Task 14). */
  actions?: ReactNode
  children: ReactNode
}

/** Topbar + vùng nội dung của mỗi trang trong AppShell. Tiêu đề trang là `h1` duy nhất. */
export function Page({ title, subtitle, back, search, actions, children }: PageProps) {
  return (
    <>
      <header className="sticky top-0 z-20 border-b border-outline-variant/50 bg-surface/95 px-8 py-4">
        <div className="mx-auto flex max-w-content items-center justify-between gap-4">
          <div className="flex min-w-0 items-center gap-3">
            {back && (
              <Link
                to={back.to}
                aria-label={m.back(back.label)}
                className="inline-flex size-10 shrink-0 items-center justify-center rounded-full border border-outline-variant/70 bg-surface-container-lowest text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
              >
                <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                  arrow_back
                </span>
              </Link>
            )}
            <div className="flex min-w-0 flex-col">
              <h1 className="text-balance font-headline text-headline-md text-on-surface">{title}</h1>
              {subtitle && <p className="font-body text-body-md text-on-surface-variant">{subtitle}</p>}
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-3">
            {search ?? <GlobalSearch />}
            <StreakBadge />
            {actions}
          </div>
        </div>
      </header>
      <div className="flex-1 px-8 py-8">
        <div className="mx-auto max-w-content">{children}</div>
      </div>
    </>
  )
}
