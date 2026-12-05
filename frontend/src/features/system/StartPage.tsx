import { BrandMark } from '@/app/BrandMark'
import { messages } from '@/app/messages'
import { useCsrf } from '@/features/system/hooks'
import { errorMessage } from '@/lib/errors'

/**
 * Trang khởi động tạm của Task 4: lấy cookie CSRF qua proxy /api để kiểm chứng khung FE nối được BE.
 * Task 5 thay bằng luồng Đăng nhập theo login.html.
 */
export function StartPage() {
  const csrf = useCsrf()

  return (
    <main className="flex min-h-screen items-center justify-center bg-surface-container-low p-page-margin">
      <section className="flex w-full max-w-md flex-col gap-6 rounded-xl border border-outline-variant/60 bg-surface-container-lowest p-8 shadow-sm">
        <BrandMark />
        <h1 className="font-headline text-headline-md text-on-surface">{messages.start.tagline}</h1>

        <div role="status" aria-live="polite" className="text-body-md">
          {csrf.isPending && (
            <p className="flex items-center gap-2 text-on-surface-variant">
              <span className="material-symbols-outlined animate-spin text-[20px]" aria-hidden="true">
                progress_activity
              </span>
              {messages.start.checking}
            </p>
          )}
          {csrf.isSuccess && (
            <p className="flex items-center gap-2 text-success">
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                check_circle
              </span>
              {messages.start.ready}
            </p>
          )}
        </div>

        {csrf.isError && (
          <div role="alert" className="flex flex-col items-start gap-3 rounded-md bg-error-container p-4 text-on-error-container">
            <p className="flex items-center gap-2 text-body-md">
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                error
              </span>
              {errorMessage(csrf.error)}
            </p>
            <button
              type="button"
              onClick={() => void csrf.refetch()}
              className="rounded-md bg-primary px-4 py-2 text-label-lg text-on-primary transition-colors duration-state-change hover:bg-primary/90"
            >
              {messages.start.retry}
            </button>
          </div>
        )}
      </section>
    </main>
  )
}
