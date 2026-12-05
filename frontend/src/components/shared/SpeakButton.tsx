import { sharedMessages as m } from '@/components/shared/messages'
import { speak, speechSupported } from '@/lib/speech'
import { cn } from '@/lib/utils'

interface SpeakButtonProps {
  text: string
  /** Nhãn cho trình đọc màn hình, ví dụ "Nghe phát âm từ streamline". */
  label?: string
  className?: string
}

/** Nút loa phát âm từ. Trình duyệt không hỗ trợ giọng đọc thì không hiện nút (không lỗi). */
export function SpeakButton({ text, label, className }: SpeakButtonProps) {
  if (!speechSupported()) return null
  return (
    <button
      type="button"
      aria-label={label ?? m.speak(text)}
      onClick={() => speak(text)}
      className={cn(
        'inline-flex size-7 shrink-0 items-center justify-center rounded-full bg-surface-container-low text-on-surface-variant transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container',
        className,
      )}
    >
      <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
        volume_up
      </span>
    </button>
  )
}
