/** Logo thống nhất của Voca Smart: biểu tượng auto_stories trên nền primary (theo dashboard.html). */
export function BrandMark() {
  return (
    <span className="flex items-center gap-3">
      <span className="inline-flex size-9 items-center justify-center rounded-md bg-primary text-on-primary">
        <span className="material-symbols-outlined text-[20px]" aria-hidden="true">
          auto_stories
        </span>
      </span>
      <span className="font-headline text-title-lg text-on-surface">Voca Smart</span>
    </span>
  )
}
