/** Đọc `?q=&page=` của trang danh mục. `page` trên URL đếm từ 1 cho dễ đọc; trả về đếm từ 0. */
export function readWordQuery(params: URLSearchParams): { q: string; page: number } {
  const q = (params.get('q') ?? '').trim().slice(0, 50)
  const raw = Number.parseInt(params.get('page') ?? '1', 10)
  const page = Number.isFinite(raw) && raw >= 1 ? raw - 1 : 0
  return { q, page }
}
