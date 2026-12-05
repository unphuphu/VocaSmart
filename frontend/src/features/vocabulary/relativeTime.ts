import { vocabularyMessages as m } from '@/features/vocabulary/messages'

/** "Mới", "5 phút trước", "2 giờ trước", "3 ngày trước" cho mục Vừa thêm gần đây. */
export function addedAgo(createdAt: string, now: number = Date.now()): string {
  const minutes = Math.floor((now - new Date(createdAt).getTime()) / 60_000)
  if (minutes < 1) return m.wordForm.justNow
  if (minutes < 60) return m.wordForm.minutesAgo(minutes)
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return m.wordForm.hoursAgo(hours)
  return m.wordForm.daysAgo(Math.floor(hours / 24))
}
