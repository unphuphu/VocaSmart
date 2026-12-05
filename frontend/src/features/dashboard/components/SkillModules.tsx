import type { ReactNode } from 'react'
import { Link } from 'react-router'

import { isFeatureEnabled, type FeatureKey } from '@/app/layout/navItems'
import { useMe } from '@/features/auth/hooks'
import type { GrammarSummary } from '@/features/dashboard/api'
import { dashboardMessages } from '@/features/dashboard/messages'

const m = dashboardMessages.skills

const cardBase =
  'flex h-full flex-col justify-between gap-3 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-5'
const linkCard = `group ${cardBase} transition-colors duration-state-change ease-state-change hover:border-primary hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary`

const AI_MODULES: { feature: FeatureKey; to: string; icon: string; text: { title: string; description: string } }[] = [
  { feature: 'translation', to: '/translate', icon: 'translate', text: m.translation },
  { feature: 'shadowing', to: '/shadowing', icon: 'graphic_eq', text: m.shadowing },
  { feature: 'chat', to: '/chat', icon: 'forum', text: m.chat },
]

/**
 * Khối "Luyện tập kỹ năng" (dashboard.html): thẻ Ngữ pháp có dòng trạng thái thật từ `GET /dashboard`; Dịch,
 * Shadowing, Chat AI ở v1.0 hiện "Sắp ra mắt" và không bấm được (PRD 2a). Khi tính năng được bật, thẻ thành liên kết;
 * dòng trạng thái v1.1 làm ở Task 46.
 */
export function SkillModules({ grammar }: { grammar: GrammarSummary }) {
  const me = useMe()

  return (
    <section aria-labelledby="dashboard-skills-title" className="flex flex-col gap-4">
      <h2 id="dashboard-skills-title" className="font-headline text-title-lg text-on-surface">
        {m.title}
      </h2>
      <ul className="grid grid-cols-2 items-stretch gap-4">
        <li>
          <Link to="/grammar" className={linkCard}>
            <ModuleHeader
              icon="menu_book"
              title={m.grammar.title}
              description={m.grammar.description(grammar.tenseCount, grammar.structureCount)}
            />
            <ModuleFooter>
              <span className="font-label text-label-sm text-on-surface-variant">
                {grammar.currentTense ? m.grammar.current(grammar.currentTense.titleVi) : m.grammar.allLearned}
              </span>
              <span className="font-mono text-mono-md text-primary tabular-nums">
                {m.grammar.learned(grammar.learnedTenses, grammar.tenseCount)}
              </span>
            </ModuleFooter>
          </Link>
        </li>
        {AI_MODULES.map(({ feature, to, icon, text }) => (
          <li key={feature}>
            {isFeatureEnabled(me.data, feature) ? (
              <Link to={to} className={linkCard}>
                <ModuleHeader icon={icon} title={text.title} description={text.description} />
                <ModuleFooter>
                  <span className="font-label text-label-sm text-on-surface-variant">{m.open}</span>
                  <span
                    className="material-symbols-outlined text-[18px] text-outline group-hover:text-primary"
                    aria-hidden="true"
                  >
                    arrow_forward
                  </span>
                </ModuleFooter>
              </Link>
            ) : (
              <div aria-disabled="true" className={`${cardBase} cursor-not-allowed`}>
                <ModuleHeader icon={icon} title={text.title} description={text.description} muted />
                <ModuleFooter>
                  <span className="rounded-full bg-surface-container-high px-2.5 py-0.5 font-label text-label-sm text-on-surface-variant">
                    {m.comingSoon}
                  </span>
                </ModuleFooter>
              </div>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}

function ModuleHeader({
  icon,
  title,
  description,
  muted = false,
}: {
  icon: string
  title: string
  description: string
  muted?: boolean
}) {
  return (
    <div className="flex items-start justify-between gap-3">
      <div className="flex flex-col gap-1">
        <h3
          className={
            muted
              ? 'font-headline text-title-lg text-on-surface-variant'
              : 'font-headline text-title-lg text-on-surface group-hover:text-primary'
          }
        >
          {title}
        </h3>
        <p className="font-body text-body-md text-on-surface-variant">{description}</p>
      </div>
      <span
        className={
          muted
            ? 'inline-flex size-10 shrink-0 items-center justify-center rounded-md bg-surface-container-low text-on-surface-variant'
            : 'inline-flex size-10 shrink-0 items-center justify-center rounded-md bg-surface-container-low text-primary'
        }
        aria-hidden="true"
      >
        <span className="material-symbols-outlined text-[20px]">{icon}</span>
      </span>
    </div>
  )
}

function ModuleFooter({ children }: { children: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-2 border-t border-outline-variant/40 pt-2">{children}</div>
  )
}
