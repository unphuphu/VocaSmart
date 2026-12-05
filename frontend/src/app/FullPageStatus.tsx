import { messages } from '@/app/messages'
import { errorMessage } from '@/lib/errors'

/** Trạng thái đang tải toàn trang, dùng khi chưa biết người dùng đã đăng nhập hay chưa. */
export function FullPageLoading() {
  return (
    <main className="flex min-h-screen items-center justify-center bg-surface">
      <p role="status" className="flex items-center gap-2 text-body-md text-on-surface-variant">
        <span className="material-symbols-outlined animate-spin text-[24px] text-primary" aria-hidden="true">
          progress_activity
        </span>
        {messages.common.loading}
      </p>
    </main>
  )
}

/** Lỗi toàn trang (mất kết nối, máy chủ lỗi) kèm nút thử lại. */
export function FullPageError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <main className="flex min-h-screen items-center justify-center bg-surface p-page-margin">
      <div
        role="alert"
        className="flex max-w-md flex-col items-center gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 text-center shadow-sm"
      >
        <span className="material-symbols-outlined text-[40px] text-error" aria-hidden="true">
          cloud_off
        </span>
        <p className="text-body-lg text-on-surface">{errorMessage(error)}</p>
        <button
          type="button"
          onClick={onRetry}
          className="rounded-full bg-primary px-6 py-2.5 font-label text-label-lg text-on-primary transition-colors duration-state-change hover:bg-primary-container"
        >
          {messages.common.retry}
        </button>
      </div>
    </main>
  )
}
