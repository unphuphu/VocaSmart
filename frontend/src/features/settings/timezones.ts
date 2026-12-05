/** Danh sách múi giờ IANA của trình duyệt; luôn có múi giờ hiện tại dù trình duyệt không liệt kê (ví dụ `UTC`). */
export function timezoneOptions(current: string): string[] {
  const zones = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf('timeZone') : []
  return zones.includes(current) ? zones : [current, ...zones]
}
