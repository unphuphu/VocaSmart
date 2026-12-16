import { useId, useState } from 'react'

import { SelectField } from '@/components/form/SelectField'
import type { ImportPreview, PreviewRule, PreviewTopic } from '@/features/importing/api'
import { IssueList } from '@/features/importing/components/IssueList'
import { RowStatusBadge } from '@/features/importing/components/RowStatusBadge'
import { importMessages as m } from '@/features/importing/messages'
import { GrammarLesson } from '@/features/grammar/components/GrammarLesson'
import type { CategoryOption, PartOfSpeech } from '@/features/vocabulary/api'
import { vocabularyMessages } from '@/features/vocabulary/messages'
import { cn } from '@/lib/utils'

const POS = vocabularyMessages.words.partOfSpeech as Record<string, string>
const SAME = '__same__'

interface ImportPreviewPanelProps {
  preview: ImportPreview
  categories: CategoryOption[]
  /** Tên chủ đề ⇒ id danh mục người dùng chọn. */
  topicCategories: Record<string, string>
  onTopicCategoryChange: (topic: string, categoryId: string | null) => void
}

/**
 * Kết quả kiểm tra một file (PRD 4.11): thẻ số liệu, lưu ý về file, từ theo chủ đề (chọn danh mục đích cho từng chủ
 * đề), cấu trúc ngữ pháp và thì sẽ liên kết. Mỗi dòng có nhãn trạng thái bằng chữ và lý do.
 */
export function ImportPreviewPanel({ preview, categories, topicCategories, onTopicCategoryChange }: ImportPreviewPanelProps) {
  const headingId = useId()
  const fileWarnings = preview.fileIssues

  return (
    <section aria-labelledby={headingId} className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h2 id={headingId} className="font-headline text-headline-md text-on-surface">
            {m.preview.heading}
          </h2>
          {preview.session !== null && (
            <p className="flex flex-wrap items-center gap-2 font-body text-body-md text-on-surface-variant">
              <span className="inline-flex items-center rounded-full bg-primary px-3 py-0.5 font-label text-label-sm text-on-primary">
                {m.preview.session(preview.session)}
              </span>
              {preview.studiedFrom && (
                <span className="inline-flex items-center gap-1">
                  <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
                    calendar_month
                  </span>
                  {m.preview.dates(preview.studiedFrom, preview.studiedTo)}
                </span>
              )}
            </p>
          )}
        </div>
        <dl className="grid grid-cols-5 gap-2">
          <Stat label={m.preview.stats.words} value={preview.summary.words} />
          <Stat label={m.preview.stats.grammar} value={preview.summary.grammar} />
          <Stat label={m.preview.stats.warnings} value={preview.summary.warningRows} tone="warning" />
          <Stat label={m.preview.stats.duplicates} value={preview.summary.duplicateRows} />
          <Stat label={m.preview.stats.errors} value={preview.summary.errorRows} tone="error" />
        </dl>
      </div>

      {(preview.alreadyImportedAt || preview.lessonExists) && preview.session !== null && (
        <div role="status" className="flex items-start gap-3 rounded-lg border border-primary/30 bg-secondary-container/40 px-4 py-3">
          <span className="material-symbols-outlined text-[20px] text-primary" aria-hidden="true">
            history
          </span>
          <div className="flex flex-col gap-0.5 font-body text-body-md text-on-surface">
            {preview.alreadyImportedAt && <p>{m.preview.alreadyImported(formatTime(preview.alreadyImportedAt))}</p>}
            {preview.lessonExists && <p>{m.preview.lessonExists(preview.session)}</p>}
          </div>
        </div>
      )}

      {fileWarnings.length > 0 && (
        <div className="rounded-lg border border-outline-variant/70 bg-surface-container-low px-4 py-3">
          <p className="mb-1.5 font-label text-label-lg text-on-surface">{m.preview.fileNotes}</p>
          <IssueList issues={fileWarnings} />
        </div>
      )}

      {preview.topics.map((topic) => (
        <TopicTable
          key={topic.name}
          topic={topic}
          categories={categories}
          selected={topicCategories[topic.name] ?? null}
          onChange={(categoryId) => onTopicCategoryChange(topic.name, categoryId)}
        />
      ))}

      <GrammarPreview rules={preview.grammar} tenses={preview.tenses} />
    </section>
  )
}

function Stat({ label, value, tone }: { label: string; value: number; tone?: 'warning' | 'error' }) {
  return (
    <div
      className={cn(
        'flex min-w-20 flex-col items-center rounded-md border px-3 py-2',
        tone === 'error' && value > 0
          ? 'border-error/40 bg-error-container/50'
          : tone === 'warning' && value > 0
            ? 'border-tertiary/40 bg-tertiary/10'
            : 'border-outline-variant/60 bg-surface-container-lowest',
      )}
    >
      <dt className="order-2 font-label text-label-sm text-on-surface-variant">{label}</dt>
      <dd className="order-1 font-headline text-title-lg text-on-surface tabular-nums">{value}</dd>
    </div>
  )
}

function TopicTable({
  topic,
  categories,
  selected,
  onChange,
}: {
  topic: PreviewTopic
  categories: CategoryOption[]
  selected: string | null
  onChange: (categoryId: string | null) => void
}) {
  const selectId = useId()
  const sameName = categories.find((c) => c.name.toLowerCase() === topic.name.toLowerCase())
  const options = [
    {
      value: SAME,
      label: sameName ? m.preview.sameName(sameName.name) : m.preview.newCategory(topic.name),
    },
    ...categories.filter((c) => c.id !== sameName?.id).map((c) => ({ value: c.id, label: c.name })),
  ]

  return (
    <section className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="flex flex-col gap-1">
          <h3 className="font-headline text-title-lg text-on-surface">{m.preview.topic(topic.name, topic.words.length)}</h3>
          {topic.description && <p className="font-body text-body-md text-on-surface-variant">{topic.description}</p>}
          <IssueList issues={topic.issues} />
        </div>
        <div className="w-80">
          <SelectField
            id={selectId}
            label={m.preview.category}
            options={options}
            value={selected ?? SAME}
            onChange={(event) => onChange(event.target.value === SAME ? null : event.target.value)}
          />
        </div>
      </div>
      <div className="overflow-hidden rounded-md border border-outline-variant/50">
        <table className="w-full table-fixed border-collapse text-left">
          <caption className="sr-only">{m.preview.wordsTable(topic.name)}</caption>
          <thead className="bg-surface-container-low">
            <tr className="font-label text-label-sm text-on-surface-variant">
              <th scope="col" className="w-[24%] px-4 py-2.5">{m.preview.columns.term}</th>
              <th scope="col" className="w-[28%] px-4 py-2.5">{m.preview.columns.meaning}</th>
              <th scope="col" className="px-4 py-2.5">{m.preview.columns.example}</th>
              <th scope="col" className="w-36 px-4 py-2.5">{m.preview.columns.status}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-outline-variant/40">
            {topic.words.map((word) => (
              <tr key={word.index} className={cn('align-top', word.status === 'ERROR' && 'bg-error-container/20')}>
                <td className="px-4 py-3">
                  <span lang="en" className="font-headline text-title-md break-words text-on-surface">
                    {word.term || '—'}
                  </span>
                  {word.partOfSpeech && (
                    <span className="block font-label text-label-sm text-on-surface-variant">
                      {POS[word.partOfSpeech as PartOfSpeech] ?? word.partOfSpeech}
                    </span>
                  )}
                </td>
                <td className="px-4 py-3 font-body text-body-md break-words text-on-surface">{word.meaning || '—'}</td>
                <td className="px-4 py-3">
                  {word.example && (
                    <p lang="en" className="font-body text-label-sm break-words text-on-surface">
                      {word.example}
                    </p>
                  )}
                  {word.exampleMeaning && (
                    <p className="font-body text-label-sm break-words text-on-surface-variant">{word.exampleMeaning}</p>
                  )}
                  <IssueList issues={word.issues} className="mt-1.5" />
                </td>
                <td className="px-4 py-3">
                  <RowStatusBadge status={word.status} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}

function GrammarPreview({ rules, tenses }: { rules: PreviewRule[]; tenses: string[] }) {
  return (
    <section className="flex flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-xs">
      <h3 className="font-headline text-title-lg text-on-surface">{m.preview.grammarHeading}</h3>
      {rules.length === 0 ? (
        <p className="font-body text-body-md text-on-surface-variant">{m.preview.noGrammar}</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {rules.map((rule) => (
            <RuleRow key={rule.index} rule={rule} />
          ))}
        </ul>
      )}
      {tenses.length > 0 && (
        <div className="flex flex-col gap-2 border-t border-outline-variant/50 pt-4">
          <p className="font-label text-label-lg text-on-surface">{m.preview.tensesHeading}</p>
          <ul className="flex flex-wrap gap-2">
            {tenses.map((tense) => (
              <li
                key={tense}
                lang="en"
                className="inline-flex items-center gap-1 rounded-full bg-secondary-container px-3 py-1 font-label text-label-sm text-on-secondary-container"
              >
                <span className="material-symbols-outlined text-[14px]" aria-hidden="true">
                  link
                </span>
                {tense}
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  )
}

function RuleRow({ rule }: { rule: PreviewRule }) {
  const [open, setOpen] = useState(false)
  const detailsId = useId()
  return (
    <li
      className={cn(
        'flex flex-col gap-2 rounded-md border border-outline-variant/50 px-4 py-3',
        rule.status === 'ERROR' ? 'bg-error-container/20' : 'bg-surface-container-low/60',
      )}
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex min-w-0 flex-col gap-1">
          <p className="font-headline text-title-md break-words text-on-surface">{rule.title || '—'}</p>
          <p lang="en" className="font-mono text-label-sm break-words text-primary">
            {rule.formula}
          </p>
        </div>
        <RowStatusBadge status={rule.status} />
      </div>
      <IssueList issues={rule.issues} />
      {rule.details && (
        <div>
          <button
            type="button"
            aria-expanded={open}
            aria-controls={detailsId}
            onClick={() => setOpen((value) => !value)}
            className="inline-flex items-center gap-1 rounded-full font-label text-label-sm text-primary hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
          >
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              {open ? 'expand_less' : 'expand_more'}
            </span>
            {m.preview.showDetails}
          </button>
          <div id={detailsId} hidden={!open} className="mt-2">
            {open && <GrammarLesson details={rule.details} />}
          </div>
        </div>
      )}
    </li>
  )
}

function formatTime(iso: string) {
  return new Date(iso).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })
}
