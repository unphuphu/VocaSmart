import { Link } from 'react-router'

import type { DashboardCategory } from '@/features/dashboard/api'
import { dashboardMessages } from '@/features/dashboard/messages'

const m = dashboardMessages.categories

/** Thẻ "Danh mục từ mới" (dashboard.html): tối đa 3 danh mục nhiều từ cần ôn nhất, link *Quản lý*, nút tạo danh mục. */
export function DashboardCategories({ categories }: { categories: DashboardCategory[] }) {
  return (
    <article
      aria-labelledby="dashboard-categories-title"
      className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs"
    >
      <header className="flex items-center justify-between gap-2">
        <h2 id="dashboard-categories-title" className="font-headline text-title-lg text-on-surface">
          {m.title}
        </h2>
        <Link
          to="/categories"
          className="rounded-md font-label text-label-sm text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          {m.manage}
        </Link>
      </header>

      {categories.length === 0 ? (
        <p className="rounded-md bg-surface-container-low p-3.5 text-body-md text-on-surface-variant">{m.empty}</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {categories.map((category) => (
            <li key={category.id}>
              <Link
                to={`/categories/${encodeURIComponent(category.id)}`}
                className="flex items-center justify-between gap-3 rounded-md border border-outline-variant/40 bg-surface-container-low p-3.5 transition-colors duration-state-change hover:border-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
              >
                <span className="flex min-w-0 flex-col gap-0.5">
                  <span className="truncate font-title text-title-md text-on-surface">{category.name}</span>
                  <span className="font-body text-label-sm text-on-surface-variant">{m.due(category.dueCount)}</span>
                </span>
                <span className="font-mono text-mono-md text-on-surface-variant tabular-nums">
                  <span aria-hidden="true">{category.wordCount}</span>
                  <span className="sr-only">{m.words(category.wordCount)}</span>
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}

      <Link
        to="/categories/new"
        className="inline-flex w-full items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-4 py-2 text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      >
        <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
          create_new_folder
        </span>
        <span className="font-label text-label-lg">{m.create}</span>
      </Link>
    </article>
  )
}
