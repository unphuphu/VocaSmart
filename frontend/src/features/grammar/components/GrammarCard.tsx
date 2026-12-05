import { Link, useNavigate } from 'react-router'

import type { GrammarTopic } from '@/features/grammar/api'
import { GrammarStatusBadge } from '@/features/grammar/components/GrammarStatusBadge'
import { grammarMessages as m } from '@/features/grammar/messages'

/**
 * Thẻ ngữ pháp của grammar-list.html. Cả thẻ bấm được nhờ liên kết ở tiêu đề phủ toàn thẻ (`after:inset-0`):
 * Enter mở theo hành vi gốc của liên kết, Space được bổ sung để giống nút (PRD 4.5). Vòng focus vẽ trên thẻ.
 */
export function GrammarCard({ topic }: { topic: GrammarTopic }) {
  const navigate = useNavigate()
  const to = `/grammar/${topic.id}`

  return (
    <article className="relative flex flex-col justify-between gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-5 shadow-xs transition-[border-color,box-shadow] duration-state-change has-[a:focus-visible]:ring-2 has-[a:focus-visible]:ring-primary has-[a:focus-visible]:ring-offset-2 hover:border-primary/50 hover:shadow-md">
      <div className="flex flex-col gap-3">
        <div className="flex items-start justify-between gap-2">
          <div className="flex min-w-0 flex-col">
            <h2 className="font-headline text-title-lg break-words text-on-surface">
              <Link
                to={to}
                onKeyDown={(event) => {
                  if (event.key === ' ') {
                    event.preventDefault()
                    void navigate(to)
                  }
                }}
                className="focus-visible:outline-none after:absolute after:inset-0 after:rounded-lg after:content-['']"
              >
                {topic.titleVi}
              </Link>
            </h2>
            {topic.titleEn && (
              <span lang="en" className="font-body text-label-sm text-on-surface-variant">
                {topic.titleEn}
              </span>
            )}
          </div>
          <GrammarStatusBadge status={topic.status} />
        </div>
        <div className="rounded-md bg-surface-container-low px-3.5 py-2">
          <span lang="en" className="font-mono text-mono-md break-words text-primary">
            {topic.formula}
          </span>
        </div>
        <p className="line-clamp-3 font-body text-body-md text-pretty text-on-surface-variant">{topic.description}</p>
      </div>
      <div className="flex flex-col gap-1 border-t border-outline-variant/40 pt-3">
        <span lang="en" className="font-body text-body-md break-words text-on-surface">
          {m.quoted(topic.exampleEn)}
        </span>
        {topic.exampleVi && (
          <span className="font-body text-label-sm text-on-surface-variant">{topic.exampleVi}</span>
        )}
      </div>
    </article>
  )
}
