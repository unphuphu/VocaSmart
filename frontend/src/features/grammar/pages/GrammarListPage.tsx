import { useRef, useState, type KeyboardEvent } from 'react'
import { Link, useSearchParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { QuickAddWordButton } from '@/app/layout/QuickAddWordDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import type { GrammarKind, GrammarTopic } from '@/features/grammar/api'
import { GrammarCard } from '@/features/grammar/components/GrammarCard'
import { GrammarSearch } from '@/features/grammar/components/GrammarSearch'
import { filterTopics } from '@/features/grammar/filter'
import { useGrammarList } from '@/features/grammar/hooks'
import { grammarMessages } from '@/features/grammar/messages'
import { parseTab, TAB_PARAM } from '@/features/grammar/tabs'

const m = grammarMessages.list

const TABS: GrammarKind[] = ['TENSE', 'CUSTOM']

const tabId = (kind: GrammarKind) => `grammar-tab-${TAB_PARAM[kind]}`
const panelId = (kind: GrammarKind) => `grammar-panel-${TAB_PARAM[kind]}`

const addButtonClass =
  'inline-flex items-center justify-center gap-2 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2 text-on-surface transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'

/**
 * Chuyển từ `.stitch/designs/grammar-list.html`: hai tab "Các thì tiếng Anh (12)" / "Các cấu trúc ngữ pháp (N)"
 * lưu trên `?tab=`, lưới thẻ và ô tìm ở Topbar lọc trong tab đang mở (PRD 4.5).
 */
export function GrammarListPage() {
  const [params, setParams] = useSearchParams()
  const kind = parseTab(params.get('tab'))
  const otherKind: GrammarKind = kind === 'TENSE' ? 'CUSTOM' : 'TENSE'
  const [query, setQuery] = useState('')
  const list = useGrammarList(kind)
  // Đọc cache của tab kia để số trên hai tab không biến mất trong lúc tải tab mới.
  const other = useGrammarList(otherKind, { enabled: false })
  const counts = list.data?.counts ?? other.data?.counts
  const tabRefs = useRef<Partial<Record<GrammarKind, HTMLButtonElement | null>>>({})

  const selectTab = (next: GrammarKind) =>
    setParams(
      (current) => {
        current.set('tab', TAB_PARAM[next])
        return current
      },
      { replace: true },
    )

  // Bàn phím theo mẫu Tabs của WAI-ARIA: mũi tên trái/phải, Home/End chuyển và kích hoạt tab.
  const onTabKeyDown = (event: KeyboardEvent<HTMLButtonElement>) => {
    const index = TABS.indexOf(kind)
    const targets: Record<string, number> = {
      ArrowRight: (index + 1) % TABS.length,
      ArrowLeft: (index - 1 + TABS.length) % TABS.length,
      Home: 0,
      End: TABS.length - 1,
    }
    const target = targets[event.key]
    if (target === undefined) return
    event.preventDefault()
    const next = TABS[target]!
    selectTab(next)
    tabRefs.current[next]?.focus()
  }

  const tabCount = (tab: GrammarKind) => (tab === 'TENSE' ? counts?.tenses : counts?.structures)

  return (
    <Page
      title={m.title}
      subtitle={m.subtitle}
      actions={
        <>
          <GrammarSearch value={query} onChange={setQuery} />
          <QuickAddWordButton />
        </>
      }
    >
      <div className="flex flex-col gap-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div role="tablist" aria-label={m.tabsLabel} className="flex flex-wrap items-center gap-2">
            {TABS.map((tab) => {
              const selected = tab === kind
              return (
                <button
                  key={tab}
                  ref={(element) => {
                    tabRefs.current[tab] = element
                  }}
                  id={tabId(tab)}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  aria-controls={panelId(tab)}
                  tabIndex={selected ? 0 : -1}
                  onClick={() => selectTab(tab)}
                  onKeyDown={onTabKeyDown}
                  className={
                    selected
                      ? 'inline-flex items-center gap-1.5 rounded-full bg-secondary-container px-4 py-1.5 text-on-secondary-container transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
                      : 'inline-flex items-center gap-1.5 rounded-full border border-outline-variant/70 bg-surface-container-low px-4 py-1.5 text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'
                  }
                >
                  {selected && (
                    <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                      check
                    </span>
                  )}
                  <span className="font-label text-label-sm">{m.tab(grammarMessages.kind[tab], tabCount(tab))}</span>
                </button>
              )
            })}
          </div>
          <Link to="/grammar/new" className={addButtonClass}>
            <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
              add
            </span>
            <span className="font-label text-label-lg">{m.create}</span>
          </Link>
        </div>

        <section role="tabpanel" id={panelId(kind)} aria-labelledby={tabId(kind)} className="flex flex-col gap-4">
          {list.isPending && <GridSkeleton kind={kind} />}
          {list.isError && <ErrorState error={list.error} onRetry={() => void list.refetch()} />}
          {list.isSuccess && kind === 'CUSTOM' && list.data.items.length === 0 && (
            <EmptyState
              icon="menu_book"
              title={m.emptyTitle}
              description={m.emptyDescription}
              action={
                <Link
                  to="/grammar/new"
                  className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                >
                  <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                    add
                  </span>
                  <span className="font-label text-label-lg">{m.create}</span>
                </Link>
              }
            />
          )}
          {list.isSuccess && list.data.items.length > 0 && (
            <TopicGrid kind={kind} topics={filterTopics(list.data.items, query)} query={query.trim()} />
          )}
        </section>
      </div>
    </Page>
  )
}

function TopicGrid({ kind, topics, query }: { kind: GrammarKind; topics: GrammarTopic[]; query: string }) {
  return (
    <>
      <p role="status" className={topics.length === 0 ? 'rounded-lg border border-dashed border-outline-variant px-4 py-10 text-center font-body text-body-md text-on-surface-variant' : 'sr-only'}>
        {topics.length === 0 ? m.noResults[kind](query) : ''}
      </p>
      {topics.length > 0 && (
        <ul className={kind === 'TENSE' ? 'grid grid-cols-3 gap-4' : 'grid grid-cols-2 gap-4'}>
          {topics.map((topic) => (
            <li key={topic.id} className="flex flex-col [&>article]:flex-1">
              <GrammarCard topic={topic} />
            </li>
          ))}
        </ul>
      )}
    </>
  )
}

function GridSkeleton({ kind }: { kind: GrammarKind }) {
  return (
    <div aria-busy="true" className={kind === 'TENSE' ? 'grid grid-cols-3 gap-4' : 'grid grid-cols-2 gap-4'}>
      <span className="sr-only">{m.loading}</span>
      {Array.from({ length: 6 }, (_, index) => (
        <Skeleton key={index} className="h-56 w-full" />
      ))}
    </div>
  )
}
