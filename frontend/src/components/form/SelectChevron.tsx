import { cn } from '@/lib/utils'

/**
 * Mũi tên của ô chọn bằng icon Material (UI-C), thay mũi tên của hệ điều hành. Đặt trong khung `relative` bọc
 * `<select>`; select cần `appearance-none` và chừa lề phải cho icon. Không nhận chuột để bấm xuyên xuống select.
 */
export function SelectChevron({ className }: { className?: string }) {
  return (
    <span
      className={cn(
        'material-symbols-outlined pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-[20px] text-on-surface-variant',
        className,
      )}
      aria-hidden="true"
    >
      expand_more
    </span>
  )
}
