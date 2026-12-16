import { Skeleton } from '@/components/shared/Skeleton'
import { RoadmapCard } from '@/features/lessons/components/RoadmapCard'
import { useLessons } from '@/features/lessons/hooks'

/**
 * Thẻ *Lộ trình* ở Tổng quan (PRD 4.12): buổi đang học, số từ của buổi cần ôn hôm nay, nút xem lại và nhập buổi tiếp
 * theo. Dữ liệu từ `GET /lessons` (không đổi `GET /dashboard`). Lỗi tải thì ẩn thẻ, Tổng quan vẫn dùng được.
 */
export function DashboardRoadmap() {
  const query = useLessons()
  if (query.isPending) return <Skeleton className="h-60 w-full rounded-lg" />
  if (query.isError) return null
  const { roadmap, items } = query.data
  const current = items.find((lesson) => lesson.session === roadmap.current)
  return <RoadmapCard roadmap={roadmap} currentLesson={current} compact />
}
