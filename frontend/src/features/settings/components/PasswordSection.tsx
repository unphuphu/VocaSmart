import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'

import { FormAlert } from '@/components/form/FormAlert'
import { PasswordField } from '@/components/form/PasswordField'
import { toast } from '@/components/shared/toast'
import { CardSubmit, SettingsCard } from '@/features/settings/components/SettingsCard'
import { useChangePassword } from '@/features/settings/hooks'
import { settingsMessages as m } from '@/features/settings/messages'
import { passwordSchema, type PasswordValues } from '@/features/settings/schemas'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

/** Đổi mật khẩu (PRD 4.10): nhập mật khẩu cũ; backend đăng xuất các phiên khác. */
export function PasswordSection() {
  const change = useChangePassword()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors },
  } = useForm<PasswordValues>({
    resolver: zodResolver(passwordSchema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })

  const onSubmit = handleSubmit(async ({ currentPassword, newPassword }) => {
    setFormError(null)
    try {
      await change.mutateAsync({ currentPassword, newPassword })
      reset()
      toast(m.password.changed)
    } catch (error) {
      if (error instanceof ApiError && error.status === 400) {
        // Zod đã chặn mật khẩu mới sai độ dài, nên 400 còn lại là sai mật khẩu hiện tại.
        if ('newPassword' in error.errors) {
          setError('newPassword', { message: m.errors.newPasswordTooShort }, { shouldFocus: true })
        } else {
          setError('currentPassword', { message: m.errors.currentPasswordWrong }, { shouldFocus: true })
        }
      } else {
        setFormError(errorMessage(error))
      }
    }
  })

  const toggleLabels = { showLabel: m.password.show, hideLabel: m.password.hide }
  return (
    <SettingsCard id="password" title={m.password.title} subtitle={m.password.subtitle}>
      <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
        {formError && <FormAlert message={formError} />}
        <PasswordField
          id="settings-current-password"
          label={m.password.current}
          autoComplete="current-password"
          error={errors.currentPassword?.message}
          {...toggleLabels}
          {...register('currentPassword')}
        />
        <div className="grid grid-cols-2 gap-5">
          <PasswordField
            id="settings-new-password"
            label={m.password.next}
            autoComplete="new-password"
            hint={m.password.nextHint}
            error={errors.newPassword?.message}
            {...toggleLabels}
            {...register('newPassword')}
          />
          <PasswordField
            id="settings-confirm-password"
            label={m.password.confirm}
            autoComplete="new-password"
            error={errors.confirmPassword?.message}
            {...toggleLabels}
            {...register('confirmPassword')}
          />
        </div>
        <CardSubmit pending={change.isPending} label={m.password.submit} pendingLabel={m.password.pending} />
      </form>
    </SettingsCard>
  )
}
