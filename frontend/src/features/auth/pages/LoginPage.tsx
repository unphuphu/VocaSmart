import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate, useSearchParams } from 'react-router'
import type { z } from 'zod'

import { FormAlert } from '@/components/form/FormAlert'
import { PasswordField } from '@/components/form/PasswordField'
import { SubmitButton } from '@/components/form/SubmitButton'
import { TextField } from '@/components/form/TextField'
import { AuthLayout } from '@/features/auth/components/AuthLayout'
import { useCsrf, useLogin } from '@/features/auth/hooks'
import { authMessages as m } from '@/features/auth/messages'
import { safeNext } from '@/features/auth/safeNext'
import { loginSchema, type LoginValues } from '@/features/auth/schemas'
import { errorMessage } from '@/lib/errors'

/** Chuyển từ `.stitch/designs/login.html`. Sai đăng nhập chỉ báo lỗi chung (PRD 4.1). */
export function LoginPage() {
  // Lấy cookie XSRF-TOKEN trước khi gửi form; client vẫn tự lấy lại nếu token hỏng.
  useCsrf()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const loginMutation = useLogin()
  const [formError, setFormError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<z.input<typeof loginSchema>, unknown, LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: '', password: '' },
  })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await loginMutation.mutateAsync(values)
      await navigate(safeNext(params.get('next')), { replace: true })
    } catch (error) {
      setFormError(errorMessage(error))
    }
  })

  return (
    <AuthLayout
      title={m.login.title}
      subtitle={m.login.subtitle}
      footerText={m.login.noAccount}
      footerLinkTo="/register"
      footerLinkLabel={m.login.toRegister}
    >
      <form className="flex flex-col gap-5" noValidate onSubmit={onSubmit}>
        <TextField
          id="login-username"
          label={m.fields.username}
          icon="person"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          placeholder={m.fields.usernamePlaceholder}
          error={errors.username?.message}
          {...register('username')}
        />
        <PasswordField
          id="login-password"
          label={m.fields.password}
          icon="lock"
          autoComplete="current-password"
          placeholder={m.fields.passwordPlaceholder}
          showLabel={m.fields.showPassword}
          hideLabel={m.fields.hidePassword}
          error={errors.password?.message}
          {...register('password')}
        />

        {formError && <FormAlert message={formError} />}

        <SubmitButton pending={loginMutation.isPending} pendingLabel={m.login.submitting}>
          {m.login.submit}
        </SubmitButton>
      </form>
    </AuthLayout>
  )
}
