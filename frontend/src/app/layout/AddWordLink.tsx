import { Link } from 'react-router'

import { vocabularyMessages as m } from '@/features/vocabulary/messages'

interface AddWordLinkProps {
  /** Danh mục chọn sẵn, ví dụ danh mục đang xem. */
  categoryId?: string
}

/** Nút *Thêm từ mới* ở Topbar: mở trang Thêm từ mới theo danh mục (`/words/new?categoryId=`). */
export function AddWordLink({ categoryId }: AddWordLinkProps) {
  const to = categoryId ? `/words/new?categoryId=${encodeURIComponent(categoryId)}` : '/words/new'
  return (
    <Link
      to={to}
      className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-5 py-2.5 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.98]"
    >
      <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
        add
      </span>
      <span className="font-label text-label-lg">{m.wordForm.quickOpen}</span>
    </Link>
  )
}
