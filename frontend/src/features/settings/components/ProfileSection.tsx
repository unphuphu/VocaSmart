import { zodResolver } from '@hookform/resolvers/zod'
import { useMemo, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'

import { FormAlert } from '@/components/form/FormAlert'
import { SelectField } from '@/components/form/SelectField'
import { TextField } from '@/components/form/TextField'
import { toast } from '@/components/shared/toast'
import type { Me } from '@/features/auth/api'
import { CardSubmit, SettingsCard } from '@/features/settings/components/SettingsCard'
import { useUpdateSettings } from '@/features/settings/hooks'
import { settingsMessages as m } from '@/features/settings/messages'
import {
  DAILY_GOAL_MAX,
  DAILY_GOAL_MIN,
  DISPLAY_NAME_MAX,
  profileSchema,
  type ProfileInput,
  type ProfileValues,
} from '@/features/settings/schemas'
import { timezoneOptions } from '@/features/settings/timezones'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

type FieldName = keyof ProfileValues

/** Câu báo khi backend từ chối một trường (chủ yếu là múi giờ; Zod đã chặn phần còn lại). */
const SERVER_FIELD_ERRORS: Record<FieldName, string> = {
  displayName: m.errors.displayNameTooLong,
  dailyGoal: m.errors.dailyGoalRange,
  timezone: m.errors.timezoneInvalid,
}

const DEFAULT_TIMEZONE = 'Asia/Ho_Chi_Minh'

export function ProfileSection({ me }: { me: Me }) {
  const update = useUpdateSettings()
  const [formError, setFormError] = useState<string | null>(null)
  const currentTimezone = me.timezone ?? DEFAULT_TIMEZONE
  const zones = useMemo(
    () => timezoneOptions(currentTimezone).map((zone) => ({ value: zone, label: zone })),
    [currentTimezone],
  )

  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<ProfileInput, unknown, ProfileValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      displayName: me.displayName ?? '',
      dailyGoal: String(me.dailyGoal ?? 25),
      timezone: currentTimezone,
    },
  })
  const rawName = useWatch({ control, name: 'displayName' })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await update.mutateAsync(values)
      toast(m.saved)
    } catch (error) {
      if (!(error instanceof ApiError) || !showOnField(error)) {
        setFormError(errorMessage(error))
      }
    }
  })

  /** Gắn lỗi 400 của backend vào đúng ô; không biết ô nào thì hiện lỗi chung. */
  function showOnField(error: ApiError): boolean {
    if (error.status !== 400) {
      return false
    }
    const fields = Object.keys(error.errors).filter((name): name is FieldName => name in SERVER_FIELD_ERRORS)
    fields.forEach((name, index) =>
      setError(name, { message: SERVER_FIELD_ERRORS[name] }, { shouldFocus: index === 0 }),
    )
    return fields.length > 0
  }

  return (
    <SettingsCard id="profile" title={m.profile.title} subtitle={m.profile.subtitle}>
      <form noValidate onSubmit={onSubmit} className="flex flex-col gap-5">
        {formError && <FormAlert message={formError} />}
        <TextField
          id="settings-display-name"
          label={m.profile.displayName}
          placeholder={m.profile.displayNamePlaceholder}
          autoComplete="name"
          maxLength={DISPLAY_NAME_MAX}
          counter={`${rawName.length}/${DISPLAY_NAME_MAX}`}
          error={errors.displayName?.message}
          {...register('displayName')}
        />
        <div className="grid grid-cols-2 gap-5">
          <TextField
            id="settings-daily-goal"
            label={m.profile.dailyGoal}
            type="number"
            inputMode="numeric"
            min={DAILY_GOAL_MIN}
            max={DAILY_GOAL_MAX}
            step={1}
            hint={m.profile.dailyGoalHint}
            error={errors.dailyGoal?.message}
            className="tabular-nums"
            {...register('dailyGoal')}
          />
          <SelectField
            id="settings-timezone"
            label={m.profile.timezone}
            options={zones}
            error={errors.timezone?.message}
            {...register('timezone')}
          />
        </div>
        <CardSubmit pending={update.isPending} label={m.profile.submit} pendingLabel={m.profile.pending} />
      </form>
    </SettingsCard>
  )
}
