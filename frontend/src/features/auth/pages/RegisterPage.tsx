import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm, type Resolver } from 'react-hook-form'
import { useNavigate } from 'react-router'

import { FormAlert } from '@/components/form/FormAlert'
import { PasswordField } from '@/components/form/PasswordField'
import { SubmitButton } from '@/components/form/SubmitButton'
import { TextField } from '@/components/form/TextField'
import { messages } from '@/app/messages'
import { AuthLayout } from '@/features/auth/components/AuthLayout'
import { useCsrf, useRegister } from '@/features/auth/hooks'
import { authMessages as m } from '@/features/auth/messages'
import { registerSchema, type RegisterInput, type RegisterValues } from '@/features/auth/schemas'
import { ApiError } from '@/lib/api/client'
import { errorMessage, messageForCode } from '@/lib/errors'

/** Chuyển từ `.stitch/designs/register.html`, thêm ô *Mã mời* khi hệ thống bật mã mời (kiến trúc 9.8 #16). */
export function RegisterPage() {
  const csrf = useCsrf()

  return (
    <AuthLayout
      title={m.register.title}
      subtitle={m.register.subtitle}
      footerText={m.register.hasAccount}
      footerLinkTo="/login"
      footerLinkLabel={m.register.toLogin}
    >
      {csrf.isPending && (
        <p role="status" className="flex items-center justify-center gap-2 py-6 text-body-md text-on-surface-variant">
          <span className="material-symbols-outlined animate-spin text-[20px]" aria-hidden="true">
            progress_activity
          </span>
          {m.register.loadingConfig}
        </p>
      )}
      {csrf.isError && (
        <div className="flex flex-col items-start gap-3">
          <FormAlert message={errorMessage(csrf.error)} />
          <button
            type="button"
            onClick={() => void csrf.refetch()}
            className="rounded-full border border-outline-variant px-5 py-2 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-surface-container-low"
          >
            {messages.common.retry}
          </button>
        </div>
      )}
      {csrf.isSuccess && <RegisterForm inviteRequired={csrf.data.inviteRequired} />}
    </AuthLayout>
  )
}

type FieldName = keyof RegisterValues

/** Câu báo lỗi khi backend từ chối một trường (hiếm, vì Zod đã chặn trước). */
const SERVER_FIELD_ERRORS: Record<FieldName, string> = {
  displayName: m.errors.displayNameInvalid,
  username: m.errors.usernameInvalid,
  password: m.errors.passwordInvalid,
  inviteCode: m.errors.inviteCodeTooLong,
}

function RegisterForm({ inviteRequired }: { inviteRequired: boolean }) {
  const navigate = useNavigate()
  const registerMutation = useRegister()
  const [formError, setFormError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterInput, unknown, RegisterValues>({
    resolver: zodResolver(registerSchema(inviteRequired)) as Resolver<RegisterInput, unknown, RegisterValues>,
    defaultValues: { displayName: '', username: '', password: '', inviteCode: '' },
  })

  const onSubmit = handleSubmit(async ({ inviteCode, ...values }) => {
    setFormError(null)
    try {
      await registerMutation.mutateAsync(inviteRequired ? { ...values, inviteCode } : values)
      await navigate('/', { replace: true })
    } catch (error) {
      if (!(error instanceof ApiError) || !showOnField(error)) {
        setFormError(errorMessage(error))
      }
    }
  })

  /** Gắn lỗi của backend vào đúng ô nếu được; trả về false khi phải hiện lỗi chung. */
  function showOnField(error: ApiError): boolean {
    if (error.code === 'USERNAME_TAKEN') {
      setError('username', { message: messageForCode(error.code) }, { shouldFocus: true })
      return true
    }
    if (error.code === 'INVITE_CODE_INVALID' && inviteRequired) {
      setError('inviteCode', { message: messageForCode(error.code) }, { shouldFocus: true })
      return true
    }
    if (error.code === 'VALIDATION_ERROR') {
      const fields = Object.keys(error.errors).filter((name): name is FieldName => name in SERVER_FIELD_ERRORS)
      fields.forEach((name, index) =>
        setError(name, { message: SERVER_FIELD_ERRORS[name] }, { shouldFocus: index === 0 }),
      )
      return fields.length > 0
    }
    return false
  }

  return (
    <form className="flex flex-col gap-5" noValidate onSubmit={onSubmit}>
      <TextField
        id="register-display-name"
        label={m.fields.displayName}
        icon="badge"
        autoComplete="name"
        placeholder={m.fields.displayNamePlaceholder}
        error={errors.displayName?.message}
        {...register('displayName')}
      />
      <TextField
        id="register-username"
        label={m.fields.username}
        icon="person"
        autoComplete="username"
        autoCapitalize="none"
        spellCheck={false}
        placeholder={m.fields.usernamePlaceholder}
        hint={m.fields.usernameHint}
        error={errors.username?.message}
        {...register('username')}
      />
      <PasswordField
        id="register-password"
        label={m.fields.password}
        icon="lock"
        autoComplete="new-password"
        placeholder={m.fields.newPasswordPlaceholder}
        showLabel={m.fields.showPassword}
        hideLabel={m.fields.hidePassword}
        error={errors.password?.message}
        {...register('password')}
      />
      {inviteRequired && (
        <TextField
          id="register-invite-code"
          label={m.fields.inviteCode}
          icon="key"
          autoComplete="off"
          spellCheck={false}
          placeholder={m.fields.inviteCodePlaceholder}
          error={errors.inviteCode?.message}
          {...register('inviteCode')}
        />
      )}

      {formError && <FormAlert message={formError} />}

      <SubmitButton pending={registerMutation.isPending} pendingLabel={m.register.submitting}>
        {m.register.submit}
      </SubmitButton>
    </form>
  )
}
