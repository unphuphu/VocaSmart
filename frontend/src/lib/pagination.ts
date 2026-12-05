/** Các số trang cần hiện: trang đầu, cuối và hai bên trang hiện tại; `null` là dấu "…". */
export function pageItems(page: number, totalPages: number): (number | null)[] {
  const pages = new Set([0, totalPages - 1, page - 1, page, page + 1])
  const sorted = [...pages].filter((p) => p >= 0 && p < totalPages).sort((a, b) => a - b)
  const items: (number | null)[] = []
  sorted.forEach((p, i) => {
    if (i > 0 && p - sorted[i - 1]! > 1) items.push(null)
    items.push(p)
  })
  return items
}
