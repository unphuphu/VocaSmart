import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ConfirmDialog } from '@/components/shared/ConfirmDialog'
import { EmptyState } from '@/components/shared/EmptyState'
import { ErrorState } from '@/components/shared/ErrorState'
import { Pagination } from '@/components/shared/Pagination'
import { Skeleton } from '@/components/shared/Skeleton'
import { TOPIC_MAX_LENGTH, type ConversationSummary } from '@/features/chat/api'
import {
  useConversations,
  useCreateConversation,
  useDeleteConversation,
  useSuggestedTopics,
} from '@/features/chat/hooks'
import { chatErrorMessage, chatMessages as m } from '@/features/chat/messages'

const cardClass =
  'rounded-lg border border-outline-variant/70 bg-surface-container-lowest shadow-sm'

/**
 * Chuyển từ `.stitch/designs/chat-start.html` (PRD 4.6, kiến trúc 8.4, 9.8 #7): ô nhập chủ đề, 3 chủ đề gợi ý
 * bấm là bắt đầu ngay, và danh sách lịch sử có xóa (Stitch chưa có). Mọi chữ hiển thị dạng thuần.
 */
export function ChatStartPage() {
  const navigate = useNavigate()
  const create = useCreateConversation()
  const [topic, setTopic] = useState('')

  const start = (input: string) => {
    const topicInput = input.trim()
    if (!topicInput || create.isPending) return
    create.mutate(topicInput, { onSuccess: (detail) => navigate(`/chat/${detail.id}`) })
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    start(topic)
  }

  return (
    <Page title={m.title} subtitle={m.subtitle}>
      <div className="grid grid-cols-[minmax(0,1fr)_22rem] items-start gap-6">
        <section aria-labelledby="chat-start-heading" className={`${cardClass} flex flex-col overflow-hidden`}>
          <header className="flex items-center gap-3 border-b border-outline-variant/60 bg-surface-container-low px-6 py-4">
            <span
              className="flex size-10 shrink-0 items-center justify-center rounded-full bg-primary text-on-primary"
              aria-hidden="true"
            >
              <span className="material-symbols-outlined text-[20px]">smart_toy</span>
            </span>
            <div className="flex flex-col">
              <h2 id="chat-start-heading" className="font-headline text-title-lg text-on-surface">
                {m.assistantName}
              </h2>
              <span className="font-body text-label-sm text-on-surface-variant">{m.startSubtitle}</span>
            </div>
          </header>

          <div className="flex min-h-[320px] flex-col gap-6 p-6">
            <div className="flex max-w-2xl items-start gap-3">
              <span
                className="mt-0.5 flex size-8 shrink-0 items-center justify-center rounded-full bg-secondary-container text-on-secondary-container"
                aria-hidden="true"
              >
                <span className="material-symbols-outlined text-[18px]">smart_toy</span>
              </span>
              <div className="flex flex-col gap-2 rounded-lg border border-outline-variant/60 bg-surface-container-low px-4 py-3">
                <p className="font-body text-body-md text-on-surface">{m.startPrompt}</p>
                <p className="font-body text-label-sm text-on-surface-variant">{m.startHint}</p>
              </div>
            </div>

            <SuggestedTopics disabled={create.isPending} onPick={start} />
          </div>

          <footer className="border-t border-outline-variant/60 bg-surface-container-low p-4">
            <form onSubmit={submit} className="flex items-center gap-3">
              <label htmlFor="chat-topic" className="sr-only">
                {m.topicInputLabel}
              </label>
              <input
                id="chat-topic"
                type="text"
                value={topic}
                maxLength={TOPIC_MAX_LENGTH}
                onChange={(event) => setTopic(event.target.value)}
                placeholder={m.topicPlaceholder}
                autoComplete="off"
                className="flex-1 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2.5 font-body text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:ring-2 focus:ring-primary/20 focus:outline-none"
              />
              <button
                type="submit"
                disabled={topic.trim() === '' || create.isPending}
                aria-busy={create.isPending || undefined}
                className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-sm transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-60"
              >
                <span className="font-label text-label-lg">{create.isPending ? m.topicStarting : m.topicStart}</span>
                <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                  send
                </span>
              </button>
            </form>
            {create.isError && (
              <p role="alert" className="mt-3 px-2 font-body text-body-md text-error">
                {chatErrorMessage(create.error)}
              </p>
            )}
            <p className="mt-3 px-2 font-body text-label-sm text-on-surface-variant">{m.privacy}</p>
          </footer>
        </section>

        <History />
      </div>
    </Page>
  )
}

function SuggestedTopics({ disabled, onPick }: { disabled: boolean; onPick: (topic: string) => void }) {
  const topics = useSuggestedTopics()
  return (
    <section aria-labelledby="chat-topics-heading" className="flex flex-col gap-3">
      <div className="flex items-baseline justify-between gap-2">
        <h3 id="chat-topics-heading" className="font-label text-label-lg text-on-surface">
          {m.suggestedTopics}
        </h3>
        <span className="font-body text-label-sm text-on-surface-variant">{m.suggestedTopicsHint}</span>
      </div>
      {topics.isPending && (
        <div aria-busy="true" className="grid grid-cols-3 gap-2.5">
          <span className="sr-only">{m.suggestedTopicsLoading}</span>
          <Skeleton className="h-14" />
          <Skeleton className="h-14" />
          <Skeleton className="h-14" />
        </div>
      )}
      {topics.isError && <p className="font-body text-body-md text-on-surface-variant">{m.suggestedTopicsError}</p>}
      {topics.data && (
        <ul className="grid grid-cols-3 gap-2.5">
          {topics.data.items.map((topic) => (
            <li key={topic.en} className="flex">
              <button
                type="button"
                disabled={disabled}
                aria-label={m.startTopic(topic.en)}
                onClick={() => onPick(topic.en)}
                className="flex w-full flex-col gap-0.5 rounded-md border border-outline-variant/80 bg-surface-container-lowest px-3.5 py-2.5 text-left transition-colors duration-state-change hover:bg-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-60"
              >
                <span className="font-body text-body-md text-on-surface">{topic.en}</span>
                <span className="font-body text-label-sm text-on-surface-variant">{topic.vi}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

function History() {
  const [page, setPage] = useState(0)
  const conversations = useConversations(page)
  const data = conversations.data

  // Xóa hội thoại cuối cùng của một trang (không phải trang đầu) thì lùi về trang trước thay vì hiện trang trống.
  const afterDelete = () => {
    if (page > 0 && data?.items.length === 1) setPage(page - 1)
  }

  return (
    <section aria-labelledby="chat-history-heading" className={`${cardClass} flex flex-col gap-4 p-5`}>
      <h2 id="chat-history-heading" className="font-headline text-title-lg text-on-surface">
        {m.historyTitle}
      </h2>

      {conversations.isPending && (
        <div aria-busy="true" className="flex flex-col gap-2">
          <span className="sr-only">{m.historyLoading}</span>
          <Skeleton className="h-14" />
          <Skeleton className="h-14" />
          <Skeleton className="h-14" />
        </div>
      )}
      {conversations.isError && <ErrorState error={conversations.error} onRetry={() => void conversations.refetch()} />}
      {data && data.items.length === 0 && page === 0 && (
        <EmptyState icon="forum" title={m.historyEmptyTitle} description={m.historyEmptyDescription} />
      )}
      {data && data.items.length > 0 && (
        <>
          <ul className="flex flex-col gap-2">
            {data.items.map((conversation) => (
              <HistoryItem key={conversation.id} conversation={conversation} onDeleted={afterDelete} />
            ))}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} label={m.historyPagination} />
        </>
      )}
    </section>
  )
}

function HistoryItem({ conversation, onDeleted }: { conversation: ConversationSummary; onDeleted: () => void }) {
  return (
    <li className="flex items-center gap-2 rounded-md border border-outline-variant/60 bg-surface-container-lowest pr-2 transition-colors duration-state-change hover:bg-surface-container-low">
      <Link
        to={`/chat/${conversation.id}`}
        aria-label={m.openConversation(conversation.topicEn)}
        className="flex min-w-0 flex-1 flex-col gap-0.5 rounded-md px-3.5 py-2.5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      >
        <span className="truncate font-label text-label-lg text-on-surface">{conversation.topicEn}</span>
        <span className="truncate font-body text-label-sm text-on-surface-variant">
          {m.historyMeta(conversation.characterName, conversation.messageCount)}
        </span>
      </Link>
      <DeleteConversationButton conversation={conversation} onDeleted={onDeleted} />
    </li>
  )
}

function DeleteConversationButton({
  conversation,
  onDeleted,
}: {
  conversation: ConversationSummary
  onDeleted: () => void
}) {
  const [open, setOpen] = useState(false)
  const remove = useDeleteConversation()

  return (
    <ConfirmDialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next)
        if (!next) remove.reset()
      }}
      trigger={
        <button
          type="button"
          aria-label={m.delete(conversation.topicEn)}
          className="inline-flex size-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant transition-colors duration-state-change hover:bg-error-container hover:text-error focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
            delete
          </span>
        </button>
      }
      title={m.deleteTitle}
      description={m.deleteDescription(conversation.topicEn)}
      confirmLabel={m.deleteConfirm}
      destructive
      pending={remove.isPending}
      onConfirm={() => remove.mutate(conversation.id, {
          onSuccess: () => {
            setOpen(false)
            onDeleted()
          },
        })}
    >
      {remove.isError && (
        <p role="alert" className="font-body text-body-md text-error">
          {m.deleteFailed}
        </p>
      )}
    </ConfirmDialog>
  )
}
