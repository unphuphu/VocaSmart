/** "26/11 – 27/11" từ hai ngày ISO; cùng ngày hoặc thiếu ngày kết thúc ⇒ một ngày. */
export function formatDates(from: string, to: string | null) {
  const format = (iso: string) => {
    const [, month, day] = iso.split('-')
    return `${day}/${month}`
  }
  return to && to !== from ? `${format(from)} – ${format(to)}` : format(from)
}
