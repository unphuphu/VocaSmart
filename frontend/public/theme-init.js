// Đặt class `dark` trên <html> trước khi vẽ trang để không nháy màu (kiến trúc mục 9.3).
// File tĩnh nạp đồng bộ trong index.html vì CSP `default-src 'self'` (vercel.json) chặn script inline.
// Khóa và cách suy ra phải khớp src/features/settings/theme.ts.
;(function () {
  try {
    var theme = localStorage.getItem('vocasmart-theme')
    var dark =
      theme === 'DARK' ||
      (theme !== 'LIGHT' && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches)
    if (dark) document.documentElement.classList.add('dark')
  } catch (e) {
    // Không đọc được localStorage: để giao diện sáng, React sẽ áp dụng cài đặt sau khi tải hồ sơ.
  }
})()
