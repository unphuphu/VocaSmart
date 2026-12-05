import { sharedMessages as m } from '@/components/shared/messages'
import { errorMessage } from '@/lib/errors'

interface ErrorStateProps {
  error: unknown
  onRetry?: () => void
}

/** Lỗi khi tải dữ liệu của một vùng màn hình, kèm nút thử lại. */
export function ErrorState({ error, onRetry }: ErrorStateProps) {
  return (
    <div
      role="alert"
      className="flex flex-col items-center gap-3 rounded-lg border border-error/30 bg-error-container/40 px-6 py-10 text-center"
    >
      <span className="material-symbols-outlined text-[32px] text-error" aria-hidden="true">
        error
      </span>
      <p className="max-w-md text-body-md text-on-surface">{errorMessage(error)}</p>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-surface-container-low"
        >
          {m.retry}
        </button>
      )}
    </div>
  )
}
