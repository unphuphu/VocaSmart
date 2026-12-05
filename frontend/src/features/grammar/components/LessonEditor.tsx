import { useRef, type ComponentPropsWithRef } from 'react'

import { insertLessonLine, type LessonInsert } from '@/features/grammar/lesson'
import { grammarMessages } from '@/features/grammar/messages'

const m = grammarMessages.form.lesson

const INSERT_BUTTONS: { kind: LessonInsert; icon: string }[] = [
  { kind: 'heading', icon: 'title' },
  { kind: 'formula', icon: 'function' },
  { kind: 'bullet', icon: 'format_list_bulleted' },
  { kind: 'point', icon: 'format_list_numbered' },
  { kind: 'example', icon: 'translate' },
]

type TextareaProps = Omit<ComponentPropsWithRef<'textarea'>, 'id' | 'value' | 'defaultValue'>

interface LessonEditorProps extends TextareaProps {
  id: string
  /** Độ dài hiện tại để hiện bộ đếm "n ký tự". */
  length: number
  /** Nội dung mới sau khi chèn ký hiệu (form gọi `setValue`). */
  onInsert: (value: string) => void
}

/**
 * Ô soạn *Bài học chi tiết* của cấu trúc cá nhân (Q48): thanh công cụ chèn ký hiệu đầu dòng, ô nhiều dòng không giới
 * hạn độ dài và hướng dẫn cách viết. Cùng định dạng với bài học của 12 thì (kiến trúc mục 7.4).
 */
export function LessonEditor({ id, length, onInsert, ref, ...props }: LessonEditorProps) {
  const textarea = useRef<HTMLTextAreaElement | null>(null)
  const guideId = `${id}-guide`
  const counterId = `${id}-counter`

  const insert = (kind: LessonInsert) => {
    const el = textarea.current
    if (!el) return
    const next = insertLessonLine(el.value, el.selectionStart, kind)
    onInsert(next.value)
    // Đợi React ghi giá trị mới rồi mới đặt con trỏ ngay sau ký hiệu.
    requestAnimationFrame(() => {
      el.focus()
      el.setSelectionRange(next.cursor, next.cursor)
    })
  }

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-label text-label-lg text-on-surface">
        {m.label}
      </label>
      <div
        role="group"
        aria-label={m.toolbar}
        className="flex flex-wrap gap-2 rounded-md border border-outline-variant/50 bg-surface-container-low px-2 py-2"
      >
        {INSERT_BUTTONS.map(({ kind, icon }) => (
          <button
            key={kind}
            type="button"
            onClick={() => insert(kind)}
            className="inline-flex items-center gap-1.5 rounded-full border border-outline-variant/70 bg-surface-container-lowest px-3 py-1 text-on-surface transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
          >
            <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
              {icon}
            </span>
            <span className="font-label text-label-sm">{m.insert[kind]}</span>
          </button>
        ))}
      </div>
      <textarea
        {...props}
        id={id}
        ref={(el) => {
          textarea.current = el
          if (typeof ref === 'function') ref(el)
          else if (ref) ref.current = el
        }}
        rows={14}
        spellCheck={false}
        aria-describedby={`${guideId} ${counterId}`}
        placeholder={m.placeholder}
        className="w-full resize-y rounded-md border border-outline-variant bg-surface-container-lowest px-4 py-2.5 font-mono text-label-sm leading-6 text-on-surface outline-none transition-colors duration-state-change placeholder:text-on-surface-variant/70 focus:border-primary focus:ring-1 focus:ring-primary"
      />
      <div className="flex items-start justify-between gap-3">
        <details className="group font-body text-label-sm text-on-surface-variant">
          <summary className="cursor-pointer rounded-sm font-label text-label-sm text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary">
            {m.guideTitle}
          </summary>
          <div id={guideId} className="mt-2 flex flex-col gap-1">
            <ul className="flex flex-col gap-1">
              {m.guide.map(([marker, meaning]) => (
                <li key={marker}>
                  <code className="rounded-sm bg-surface-container-low px-1.5 py-0.5 font-mono text-primary">{marker}</code>{' '}
                  {meaning}
                </li>
              ))}
            </ul>
            <p>{m.guideOther}</p>
          </div>
        </details>
        <span id={counterId} className="shrink-0 font-mono text-label-sm text-on-surface-variant tabular-nums">
          {grammarMessages.form.counterUnlimited(length)}
        </span>
      </div>
    </div>
  )
}
