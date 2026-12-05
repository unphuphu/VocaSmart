import type { ReactNode } from 'react'

interface SubmitButtonProps {
  pending: boolean
  pendingLabel: string
  children: ReactNode
}

/** Nút chính dạng viên thuốc (button-primary của Stitch). Khi đang gửi thì khóa nút và đổi nhãn. */
export function SubmitButton({ pending, pendingLabel, children }: SubmitButtonProps) {
  return (
    <button
      type="submit"
      disabled={pending}
      aria-busy={pending || undefined}
      className="inline-flex w-full items-center justify-center gap-2 rounded-full bg-primary px-6 py-3 text-on-primary shadow-xs transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70"
    >
      {pending && (
        <span className="material-symbols-outlined animate-spin text-[20px]" aria-hidden="true">
          progress_activity
        </span>
      )}
      <span className="font-label text-label-lg">{pending ? pendingLabel : children}</span>
    </button>
  )
}
