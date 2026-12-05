/**
 * Kho toast dùng chung, hiển thị bởi `Toaster` trong AppShell. Kiến trúc mục 1.3 ghi `sonner`, nhưng sonner tự chèn
 * thẻ `<style>` lúc chạy và bị CSP `default-src 'self'` của vercel.json chặn, nên làm bằng React thuần.
 */
export interface ToastItem {
  id: number
  message: string
}

let items: ToastItem[] = []
let nextId = 1
const listeners = new Set<() => void>()

function emit(next: ToastItem[]) {
  items = next
  listeners.forEach((listener) => listener())
}

export function subscribeToasts(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export function getToasts(): ToastItem[] {
  return items
}

/** Hiện một toast. Gọi được từ bất cứ đâu, kể cả ngay trước khi điều hướng sang trang khác. */
export function toast(message: string) {
  emit([...items, { id: nextId++, message }])
}

export function dismissToast(id: number) {
  emit(items.filter((item) => item.id !== id))
}

export function clearToasts() {
  emit([])
}
