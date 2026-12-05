import { useState } from 'react'

import { TextField, type TextFieldProps } from '@/components/form/TextField'

interface PasswordFieldProps extends Omit<TextFieldProps, 'type' | 'trailing'> {
  showLabel: string
  hideLabel: string
}

/** Ô mật khẩu có nút hiện/ẩn (PRD 4.1). Nút có nhãn đổi theo trạng thái cho trình đọc màn hình. */
export function PasswordField({ showLabel, hideLabel, ...props }: PasswordFieldProps) {
  const [visible, setVisible] = useState(false)

  return (
    <TextField
      {...props}
      type={visible ? 'text' : 'password'}
      trailing={
        <button
          type="button"
          onClick={() => setVisible((current) => !current)}
          aria-label={visible ? hideLabel : showLabel}
          aria-controls={props.id}
          className="absolute right-2.5 inline-flex size-8 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-surface-container-low"
        >
          <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
            {visible ? 'visibility_off' : 'visibility'}
          </span>
        </button>
      }
    />
  )
}
