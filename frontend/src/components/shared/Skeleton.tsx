import { cn } from '@/lib/utils'

/** Khối chờ tải. Ẩn với trình đọc màn hình; vùng chứa tự đặt `aria-busy` và chữ "Đang tải". */
export function Skeleton({ className }: { className?: string }) {
  return <div aria-hidden="true" className={cn('animate-pulse rounded-md bg-surface-container-high', className)} />
}
