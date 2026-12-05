import type { ReactNode } from 'react'
import { Link } from 'react-router'

interface AuthLayoutProps {
  title: string
  subtitle: string
  children: ReactNode
  footerText: string
  footerLinkTo: string
  footerLinkLabel: string
}

/** Khung chung của login.html và register.html: logo ở trên, thẻ nổi ở giữa, liên kết chuyển trang ở chân thẻ. */
export function AuthLayout({ title, subtitle, children, footerText, footerLinkTo, footerLinkLabel }: AuthLayoutProps) {
  return (
    <main className="flex min-h-screen flex-col items-center justify-center bg-surface p-6">
      <div className="flex w-full max-w-md flex-col gap-8">
        <div className="flex items-center justify-center gap-3">
          <div className="flex size-10 items-center justify-center rounded-md bg-primary text-on-primary shadow-sm">
            <span className="material-symbols-outlined text-[22px]" aria-hidden="true">
              auto_stories
            </span>
          </div>
          <span className="font-headline text-headline-md text-on-surface">Voca Smart</span>
        </div>

        <section className="flex flex-col gap-6 rounded-lg border border-outline-variant/70 bg-surface-container-lowest p-8 shadow-sm">
          <header className="flex flex-col gap-1.5 text-center">
            <h1 className="font-headline text-headline-lg text-on-surface">{title}</h1>
            <p className="text-pretty font-body text-body-md text-on-surface-variant">{subtitle}</p>
          </header>

          {children}

          <footer className="flex flex-wrap items-center justify-center gap-1.5 border-t border-outline-variant/50 pt-4">
            <span className="font-body text-body-md text-on-surface-variant">{footerText}</span>
            <Link to={footerLinkTo} className="font-label text-label-lg text-primary hover:underline">
              {footerLinkLabel}
            </Link>
          </footer>
        </section>
      </div>
    </main>
  )
}
