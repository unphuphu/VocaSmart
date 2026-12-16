import { StatusBadge, type StatusTone } from '@/components/shared/StatusBadge'
import type { RowStatus } from '@/features/importing/api'
import { importMessages as m } from '@/features/importing/messages'

const STYLE: Record<RowStatus, { icon: string; tone: StatusTone }> = {
  NEW: { icon: 'add_circle', tone: 'attention' },
  WARNING: { icon: 'warning', tone: 'warning' },
  DUPLICATE: { icon: 'content_copy', tone: 'muted' },
  ERROR: { icon: 'error', tone: 'error' },
}

/** Nhãn trạng thái một dòng ở bước xem trước: có chữ và icon, không chỉ dựa vào màu. */
export function RowStatusBadge({ status }: { status: RowStatus }) {
  const style = STYLE[status]
  return <StatusBadge label={m.status[status]} icon={style.icon} tone={style.tone} />
}
