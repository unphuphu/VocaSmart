import { StatusBadge, type StatusTone } from '@/components/shared/StatusBadge'
import type { LessonStatus } from '@/features/lessons/api'
import { lessonMessages as m } from '@/features/lessons/messages'

const STYLE: Record<LessonStatus, { icon: string; tone: StatusTone }> = {
  NOT_STARTED: { icon: 'radio_button_unchecked', tone: 'muted' },
  IN_PROGRESS: { icon: 'pending', tone: 'warning' },
  DONE: { icon: 'check_circle', tone: 'attention' },
}

export function LessonStatusBadge({ status }: { status: LessonStatus }) {
  return <StatusBadge label={m.status[status]} icon={STYLE[status].icon} tone={STYLE[status].tone} />
}
