import { useState } from 'react'
import { useNavigate } from 'react-router'

import { FormAlert } from '@/components/form/FormAlert'
import { PasswordField } from '@/components/form/PasswordField'
import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { SettingsCard } from '@/features/settings/components/SettingsCard'
import { useDeleteAccount } from '@/features/settings/hooks'
import { settingsMessages as m } from '@/features/settings/messages'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

/** Xóa tài khoản: hộp thoại xác nhận có ô nhập lại mật khẩu (PRD 4.10); xong thì về Đăng nhập. */
export function DangerZone() {
  const navigate = useNavigate()
  const remove = useDeleteAccount()
  const [open, setOpen] = useState(false)
  const [password, setPassword] = useState('')
  const [fieldError, setFieldError] = useState<string | null>(null)
  const [formError, setFormError] = useState<string | null>(null)

  const onOpenChange = (next: boolean) => {
    setOpen(next)
    if (!next) {
      setPassword('')
      setFieldError(null)
      setFormError(null)
    }
  }

  const onConfirm = () => {
    if (remove.isPending) {
      return
    }
    setFormError(null)
    if (!password) {
      setFieldError(m.errors.passwordRequired)
      return
    }
    setFieldError(null)
    remove.mutate(
      { password },
      {
        onSuccess: () => void navigate('/login', { replace: true }),
        onError: (error) => {
          if (error instanceof ApiError && error.status === 400) {
            setFieldError(m.errors.passwordWrong)
          } else {
            setFormError(errorMessage(error))
          }
        },
      },
    )
  }

  return (
    <SettingsCard id="danger" title={m.danger.title} subtitle={m.danger.subtitle} tone="danger">
      <div className="flex justify-end">
        <ConfirmDialog
          open={open}
          onOpenChange={onOpenChange}
          trigger={
            <button
              type="button"
              className="inline-flex items-center justify-center gap-2 rounded-full border border-error px-6 py-2.5 font-label text-label-lg text-error transition-colors duration-state-change hover:bg-error-container/40"
            >
              <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
                delete_forever
              </span>
              {m.danger.open}
            </button>
          }
          title={m.danger.dialogTitle}
          description={m.danger.dialogDescription}
          confirmLabel={remove.isPending ? m.danger.pending : m.danger.confirm}
          destructive
          pending={remove.isPending}
          onConfirm={onConfirm}
        >
          {formError && <FormAlert message={formError} />}
          <PasswordField
            id="delete-account-password"
            label={m.danger.password}
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') {
                event.preventDefault()
                onConfirm()
              }
            }}
            error={fieldError ?? undefined}
            showLabel={m.password.show}
            hideLabel={m.password.hide}
          />
        </ConfirmDialog>
      </div>
    </SettingsCard>
  )
}
