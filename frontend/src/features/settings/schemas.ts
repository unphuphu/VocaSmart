import { z } from 'zod'

import { settingsMessages } from '@/features/settings/messages'

const e = settingsMessages.errors

export const DISPLAY_NAME_MAX = 60
export const DAILY_GOAL_MIN = 1
export const DAILY_GOAL_MAX = 200
const PASSWORD_MIN = 8
const PASSWORD_MAX = 128

/** Giới hạn khớp `PATCH /users/me/settings` (Task 30) và RegisterRequest. */
export const profileSchema = z.object({
  displayName: z.string().trim().min(1, e.displayNameRequired).max(DISPLAY_NAME_MAX, e.displayNameTooLong),
  dailyGoal: z
    .string()
    .trim()
    .min(1, e.dailyGoalRequired)
    .regex(/^\d+$/, e.dailyGoalRange)
    .transform(Number)
    .pipe(z.number().min(DAILY_GOAL_MIN, e.dailyGoalRange).max(DAILY_GOAL_MAX, e.dailyGoalRange)),
  timezone: z.string().min(1, e.timezoneInvalid),
})

export type ProfileInput = z.input<typeof profileSchema>
export type ProfileValues = z.output<typeof profileSchema>

export const passwordSchema = z
  .object({
    currentPassword: z.string().min(1, e.currentPasswordRequired).max(PASSWORD_MAX, e.currentPasswordWrong),
    newPassword: z.string().min(PASSWORD_MIN, e.newPasswordTooShort).max(PASSWORD_MAX, e.newPasswordTooLong),
    confirmPassword: z.string(),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: e.confirmMismatch,
  })

export type PasswordValues = z.output<typeof passwordSchema>
