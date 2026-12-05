import { Link } from 'react-router'

import { BrandMark } from '@/app/BrandMark'
import { messages } from '@/app/messages'

export function NotFoundPage() {
  return (
    <main className="flex min-h-screen flex-col items-center justify-center gap-6 bg-background p-page-margin text-center">
      <BrandMark />
      <h1 className="font-headline text-headline-md text-on-surface">{messages.notFound.title}</h1>
      <p className="text-body-md text-on-surface-variant">{messages.notFound.description}</p>
      <Link
        to="/"
        className="rounded-md bg-primary px-5 py-2.5 text-label-lg text-on-primary transition-colors duration-state-change hover:bg-primary/90"
      >
        {messages.notFound.back}
      </Link>
    </main>
  )
}
