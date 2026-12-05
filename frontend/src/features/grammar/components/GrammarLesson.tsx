import { useId } from 'react'

import { parseLesson, type LessonBlock } from '@/features/grammar/lesson'
import { grammarMessages } from '@/features/grammar/messages'

const m = grammarMessages.detail

/**
 * Bài học chi tiết của thì hệ thống (`details`). Chỉ hiển thị văn bản thuần, không diễn giải HTML hay Markdown.
 * Mục lục là liên kết neo tới từng mục để đi nhanh bằng bàn phím trong bài dài.
 */
export function GrammarLesson({ details }: { details: string | null }) {
  const baseId = useId()
  const sections = parseLesson(details)
  if (sections.length === 0) return null

  const sectionId = (index: number) => `${baseId}-section-${index}`
  const headingId = `${baseId}-heading`
  const headed = sections.map((section, index) => ({ section, index })).filter(({ section }) => section.heading)

  return (
    <section aria-labelledby={headingId} className="flex flex-col gap-4 border-t border-outline-variant/50 pt-6">
      <h3 id={headingId} className="font-headline text-headline-md text-on-surface">
        {m.lessonLabel}
      </h3>

      {headed.length > 1 && (
        <nav aria-label={m.lessonToc} className="rounded-md border border-outline-variant/50 bg-surface-container-low px-4 py-3">
          <ul className="flex flex-wrap gap-2">
            {headed.map(({ section, index }) => (
              <li key={index}>
                <a
                  href={`#${sectionId(index)}`}
                  className="inline-flex rounded-full border border-outline-variant/70 bg-surface-container-lowest px-3 py-1 font-label text-label-sm text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                >
                  {section.heading}
                </a>
              </li>
            ))}
          </ul>
        </nav>
      )}

      {sections.map((section, index) => (
        <section key={index} id={sectionId(index)} className="flex scroll-mt-24 flex-col gap-3">
          {section.heading && <h4 className="font-label text-label-lg text-primary">{section.heading}</h4>}
          {section.blocks.map((block, blockIndex) => (
            <Block key={blockIndex} block={block} />
          ))}
        </section>
      ))}
    </section>
  )
}

function Block({ block }: { block: LessonBlock }) {
  switch (block.type) {
    case 'formula':
      return (
        <div className="flex flex-col gap-1 rounded-md border border-outline-variant/50 bg-surface-container-low px-4 py-3">
          {block.lines.map((line, i) => (
            <span key={i} lang="en" className="font-mono text-mono-md break-words text-primary">
              {line}
            </span>
          ))}
        </div>
      )
    case 'list':
      return (
        <ul className="flex list-disc flex-col gap-1.5 pl-6 font-body text-body-md text-pretty break-words text-on-surface marker:text-on-surface-variant">
          {block.items.map((item, i) => (
            <li key={i}>{item}</li>
          ))}
        </ul>
      )
    case 'examples':
      return (
        <ul className="flex flex-col gap-2">
          {block.items.map((example, i) => (
            <li
              key={i}
              className="flex flex-col gap-0.5 rounded-md border-l-4 border-primary/60 bg-surface-container-low/60 px-4 py-2.5"
            >
              <span lang="en" className="font-body text-body-md font-medium break-words text-on-surface">
                {example.en}
              </span>
              {example.vi && (
                <span className="font-body text-body-md break-words text-on-surface-variant">{example.vi}</span>
              )}
            </li>
          ))}
        </ul>
      )
    case 'point':
      return <p className="pt-1 font-body text-body-lg font-semibold text-pretty break-words text-on-surface">{block.text}</p>
    case 'paragraph':
      return <p className="font-body text-body-lg text-pretty break-words text-on-surface">{block.text}</p>
  }
}
