import * as Dialog from '@radix-ui/react-dialog'
import type { ReactNode } from 'react'

import { sharedMessages as m } from '@/components/shared/messages'
import { cn } from '@/lib/utils'

interface ConfirmDialogProps {
  /** Nút mở hộp thoại; focus quay lại nút này khi đóng. */
  trigger: ReactNode
  title: string
  description: ReactNode
  confirmLabel: string
  /** Hành động phá hủy (xóa) thì nút xác nhận màu lỗi. */
  destructive?: boolean
  pending?: boolean
  open?: boolean
  onOpenChange?: (open: boolean) => void
  onConfirm: () => void
  /** Nội dung thêm giữa mô tả và nút, ví dụ ô nhập lại mật khẩu khi xóa tài khoản. */
  children?: ReactNode
}

/**
 * Hộp thoại xác nhận (kiến trúc mục 9.4): giữ focus trong hộp thoại, `Esc` để đóng, trả focus về nút đã mở.
 * Dựa trên Radix Dialog (lõi của shadcn/ui).
 */
export function ConfirmDialog({
  trigger,
  title,
  description,
  confirmLabel,
  destructive = false,
  pending = false,
  open,
  onOpenChange,
  onConfirm,
  children,
}: ConfirmDialogProps) {
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Trigger asChild>{trigger}</Dialog.Trigger>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 z-40 bg-inverse-surface/50" />
        <Dialog.Content className="fixed top-1/2 left-1/2 z-50 flex w-full max-w-md -translate-x-1/2 -translate-y-1/2 flex-col gap-4 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-6 shadow-lg">
          <Dialog.Title className="font-headline text-title-lg text-on-surface">{title}</Dialog.Title>
          <Dialog.Description className="text-body-md text-on-surface-variant">{description}</Dialog.Description>
          {children}
          <div className="flex justify-end gap-3 pt-2">
            <Dialog.Close asChild>
              <button
                type="button"
                className="rounded-full border border-outline-variant px-5 py-2.5 font-label text-label-lg text-on-surface transition-colors duration-state-change hover:bg-surface-container-low"
              >
                {m.cancel}
              </button>
            </Dialog.Close>
            <button
              type="button"
              onClick={onConfirm}
              disabled={pending}
              aria-busy={pending || undefined}
              className={cn(
                'rounded-full px-5 py-2.5 font-label text-label-lg transition-colors duration-state-change disabled:opacity-70',
                destructive
                  ? 'bg-error text-on-error hover:bg-error/90'
                  : 'bg-primary text-on-primary hover:bg-primary-container',
              )}
            >
              {confirmLabel}
            </button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
