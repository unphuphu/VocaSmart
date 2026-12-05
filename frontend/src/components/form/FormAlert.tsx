/** Thông báo lỗi chung của form (ví dụ sai đăng nhập), đọc ngay bằng `role="alert"`. */
export function FormAlert({ message }: { message: string }) {
  return (
    <p
      role="alert"
      className="flex items-start gap-2 rounded-md bg-error-container/50 px-3.5 py-2.5 font-body text-body-md text-error"
    >
      <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
        error
      </span>
      {message}
    </p>
  )
}
