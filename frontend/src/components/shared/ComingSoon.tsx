import { EmptyState } from '@/components/shared/EmptyState'
import { sharedMessages as m } from '@/components/shared/messages'

/** Nội dung cho tính năng v1.1 khi chưa bật (PRD 4.2, kiến trúc mục 9.6). */
export function ComingSoon({ icon = 'schedule' }: { icon?: string }) {
  return <EmptyState icon={icon} title={m.comingSoon} description={m.comingSoonDescription} />
}
