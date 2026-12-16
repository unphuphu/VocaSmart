import type { ImportIssue } from '@/features/importing/api'
import { issueMessage } from '@/features/importing/messages'
import { cn } from '@/lib/utils'

/** Danh sách lý do của một dòng hoặc cả file; lỗi màu lỗi, còn lại màu chữ phụ. */
export function IssueList({ issues, className }: { issues: ImportIssue[]; className?: string }) {
  if (issues.length === 0) return null
  return (
    <ul className={cn('flex flex-col gap-1', className)}>
      {issues.map((issue, index) => (
        <li
          key={`${issue.code}-${index}`}
          className={cn(
            'flex items-start gap-1.5 font-body text-label-sm',
            isError(issue) ? 'text-error' : 'text-on-surface-variant',
          )}
        >
          <span className="material-symbols-outlined mt-px text-[14px]" aria-hidden="true">
            {isError(issue) ? 'error' : 'info'}
          </span>
          <span>{issueMessage(issue)}</span>
        </li>
      ))}
    </ul>
  )
}

const ERRORS = new Set(['REQUIRED', 'TOO_LONG', 'TOPIC_INVALID', 'TOPIC_NAME_REQUIRED', 'TOPIC_NAME_TOO_LONG'])

function isError(issue: ImportIssue) {
  return ERRORS.has(issue.code)
}
