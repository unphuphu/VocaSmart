import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'

import { Page } from '@/app/layout/Page'
import { ErrorState } from '@/components/shared/ErrorState'
import { Skeleton } from '@/components/shared/Skeleton'
import {
  CONVERSATION_MAX_MESSAGES,
  MESSAGE_MAX_LENGTH,
  type ChatCorrection,
  type ChatMessage,
  type ChatSuggestion,
  type ConversationDetail,
} from '@/features/chat/api'
import { useChatStream, useConversation } from '@/features/chat/hooks'
import { chatErrorMessage, chatMessages as m, isConversationFull, isRetryable } from '@/features/chat/messages'

const linkButton =
  'inline-flex items-center gap-1.5 rounded-full border border-outline-variant bg-surface-container-lowest px-4 py-2 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-secondary-container hover:text-on-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary'

/**
 * Chuyển từ `.stitch/designs/chat-conversation.html` (PRD 4.6, kiến trúc 8.4). Bong bóng người dùng bên phải,
 * AI bên trái; câu trả lời hiện dần theo SSE. Gợi ý chỉ điền vào ô chat, không tự gửi. Câu của người học có lỗi thì
 * hiện ô *Sửa lỗi câu* ngay dưới bong bóng (Q57).
 */
export function ChatConversationPage() {
  const { id } = useParams()
  // `key` để đổi hội thoại là dựng lại toàn bộ trạng thái stream và ô nhập.
  return <ConversationScreen key={id} id={id!} />
}

function ConversationScreen({ id }: { id: string }) {
  const conversation = useConversation(id)

  return (
    <Page title={m.title} subtitle={m.subtitle}>
      {conversation.isPending && (
        <div aria-busy="true" className="flex flex-col gap-3 rounded-lg border border-outline-variant/70 p-6">
          <span className="sr-only">{m.loadingConversation}</span>
          <Skeleton className="h-12 w-1/3" />
          <Skeleton className="h-16 w-2/3" />
          <Skeleton className="ml-auto h-12 w-1/2" />
        </div>
      )}
      {conversation.isError && (
        <div className="flex flex-col items-center gap-4">
          <ErrorState error={conversation.error} onRetry={() => void conversation.refetch()} />
          <Link to="/chat" className={linkButton}>
            {m.notFoundBack}
          </Link>
        </div>
      )}
      {conversation.data && <ConversationView detail={conversation.data} />}
    </Page>
  )
}

function ConversationView({ detail }: { detail: ConversationDetail }) {
  const { state, send } = useChatStream(detail.id)
  const [draft, setDraft] = useState('')
  const [hintOpen, setHintOpen] = useState(true)
  const inputRef = useRef<HTMLInputElement>(null)
  const logRef = useRef<HTMLDivElement>(null)

  const streaming = state.phase === 'streaming'
  const failed = state.phase === 'error'
  const full = detail.messageCount >= CONVERSATION_MAX_MESSAGES || (failed && isConversationFull(state.error))
  const last = detail.messages.at(-1)
  const suggestions: ChatSuggestion[] = streaming ? [] : last?.role === 'ASSISTANT' ? last.suggestions : []

  // Cuộn xuống tin mới nhất khi có tin hoặc chữ mới.
  useEffect(() => {
    const log = logRef.current
    if (log) log.scrollTop = log.scrollHeight
  }, [detail.messages.length, state.text, state.phase])

  const submit = async (event?: FormEvent) => {
    event?.preventDefault()
    const content = draft.trim()
    if (!content || streaming || full) return
    const sent = await send(content)
    if (sent) {
      setDraft('')
      inputRef.current?.focus()
    }
  }

  const resend = async () => {
    if (state.userContent === null || streaming) return
    if (await send(state.userContent)) {
      // Chỉ xóa ô nhập khi nó vẫn là đúng nội dung vừa gửi lại.
      setDraft((current) => (current.trim() === state.userContent ? '' : current))
      inputRef.current?.focus()
    }
  }

  const fillFromSuggestion = (suggestion: ChatSuggestion) => {
    setDraft(suggestion.en.slice(0, MESSAGE_MAX_LENGTH))
    inputRef.current?.focus()
  }

  return (
    <section aria-labelledby="chat-role-heading">
      <article className="flex flex-col overflow-hidden rounded-lg border border-outline-variant/70 bg-surface-container-lowest shadow-sm">
        <header className="flex items-center justify-between gap-4 border-b border-outline-variant/60 bg-surface-container-low px-6 py-4">
          <div className="flex min-w-0 items-center gap-3">
            <span
              className="flex size-10 shrink-0 items-center justify-center rounded-full bg-primary text-on-primary"
              aria-hidden="true"
            >
              <span className="material-symbols-outlined text-[20px]">smart_toy</span>
            </span>
            <div className="flex min-w-0 flex-col">
              <h2 id="chat-role-heading" className="font-headline text-title-lg text-on-surface">
                {m.assistantName}
              </h2>
              <span className="truncate font-body text-label-sm text-primary">
                {m.character(detail.characterName, detail.topicEn)}
              </span>
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-3">
            <Link to="/chat" className={linkButton}>
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                add
              </span>
              {m.newConversation}
            </Link>
            <button
              type="button"
              aria-expanded={hintOpen}
              aria-controls="chat-hint-panel"
              onClick={() => setHintOpen((open) => !open)}
              className={`inline-flex items-center gap-1.5 rounded-full border px-4 py-2 font-label text-label-lg transition-colors duration-state-change focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary ${
                hintOpen
                  ? 'border-primary bg-secondary-container text-on-secondary-container'
                  : 'border-outline-variant bg-surface-container-lowest text-primary hover:bg-secondary-container hover:text-on-secondary-container'
              }`}
            >
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                lightbulb
              </span>
              {m.hint}
            </button>
          </div>
        </header>

        {hintOpen && (
          <div
            id="chat-hint-panel"
            className="flex flex-col gap-3 border-b border-outline-variant/60 bg-secondary-container/50 px-6 py-4"
          >
            <div className="flex items-center justify-between gap-2">
              <span className="font-label text-label-lg text-on-surface">{m.hintTitle}</span>
              <span className="font-body text-label-sm text-on-surface-variant">{m.hintDescription}</span>
            </div>
            {suggestions.length === 0 ? (
              <p className="font-body text-body-md text-on-surface-variant">{m.hintNone}</p>
            ) : (
              <ul className="grid grid-cols-3 gap-2.5">
                {suggestions.map((suggestion) => (
                  <li key={suggestion.en} className="flex">
                    <button
                      type="button"
                      aria-label={m.useSuggestion(suggestion.en, suggestion.vi)}
                      onClick={() => fillFromSuggestion(suggestion)}
                      className="flex w-full flex-col gap-0.5 rounded-md border border-outline-variant/80 bg-surface-container-lowest px-3.5 py-2.5 text-left transition-colors duration-state-change hover:bg-secondary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                    >
                      <span className="font-body text-body-md text-on-surface">{suggestion.en}</span>
                      {suggestion.vi && (
                        <span className="font-body text-label-sm text-on-surface-variant">{suggestion.vi}</span>
                      )}
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div
          ref={logRef}
          tabIndex={0}
          className="flex max-h-[55vh] min-h-[360px] flex-col gap-4 overflow-y-auto bg-surface-container-lowest p-6 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
          aria-label={m.messagesLabel}
          role="region"
        >
          {/* Tin đã lưu nằm trong vùng aria-live; bong bóng đang stream nằm ngoài để không đọc từng chữ. */}
          <div role="log" aria-live="polite" aria-relevant="additions" className="flex flex-col gap-4">
            {detail.messages.map((message) => (
              <Bubble
                key={message.id}
                role={message.role}
                content={message.content}
                correction={message.correction ?? null}
              />
            ))}
          </div>

          {state.phase !== 'idle' && state.userContent !== null && (
            <div className="flex flex-col gap-4" aria-live="off">
              <Bubble role="USER" content={state.userContent} unsent={failed} correction={state.correction} />
              {streaming && (
                <>
                  <Bubble role="ASSISTANT" content={state.text} placeholder={m.assistantReplying} streaming />
                  <span role="status" className="sr-only">
                    {m.assistantReplyingStatus}
                  </span>
                </>
              )}
            </div>
          )}

          {failed && (
            <div
              role="alert"
              className="flex max-w-2xl flex-col gap-3 rounded-lg border border-error/30 bg-error-container/40 px-4 py-3"
            >
              <p className="font-body text-body-md text-on-surface">{chatErrorMessage(state.error)}</p>
              <div className="flex flex-wrap gap-3">
                {isRetryable(state.error) && (
                  <button
                    type="button"
                    onClick={() => void resend()}
                    className="rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2 font-label text-label-lg text-primary transition-colors duration-state-change hover:bg-surface-container-low focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
                  >
                    {m.resend}
                  </button>
                )}
                {full && (
                  <Link to="/chat" className={linkButton}>
                    {m.newConversation}
                  </Link>
                )}
              </div>
            </div>
          )}
        </div>

        <footer className="border-t border-outline-variant/60 bg-surface-container-low p-4">
          {full && !failed && (
            <p role="status" className="mb-3 flex items-center gap-3 px-2 font-body text-body-md text-on-surface">
              {m.full}
              <Link to="/chat" className={linkButton}>
                {m.newConversation}
              </Link>
            </p>
          )}
          <form onSubmit={(event) => void submit(event)} className="flex items-center gap-3">
            <label htmlFor="chat-input" className="sr-only">
              {m.messageInputLabel}
            </label>
            <input
              id="chat-input"
              ref={inputRef}
              type="text"
              value={draft}
              maxLength={MESSAGE_MAX_LENGTH}
              readOnly={streaming}
              disabled={full}
              onChange={(event) => setDraft(event.target.value)}
              placeholder={m.messagePlaceholder}
              autoComplete="off"
              aria-describedby="chat-privacy"
              className="flex-1 rounded-full border border-outline-variant bg-surface-container-lowest px-5 py-2.5 font-body text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:ring-2 focus:ring-primary/20 focus:outline-none disabled:opacity-60"
            />
            <button
              type="submit"
              disabled={draft.trim() === '' || streaming || full}
              aria-busy={streaming || undefined}
              className="inline-flex items-center justify-center gap-2 rounded-full bg-primary px-6 py-2.5 text-on-primary shadow-sm transition-colors duration-state-change hover:bg-primary-container focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:opacity-60"
            >
              <span className="font-label text-label-lg">{streaming ? m.sending : m.send}</span>
              <span className="material-symbols-outlined text-[18px]" aria-hidden="true">
                send
              </span>
            </button>
          </form>
          <div className="mt-3 flex items-start justify-between gap-4 px-2">
            <p id="chat-privacy" className="font-body text-label-sm text-on-surface-variant">
              {m.privacy}
            </p>
            {state.remainingToday !== null && (
              <p data-testid="remaining" className="shrink-0 font-body text-label-sm text-on-surface-variant">
                {m.remaining(state.remainingToday)}
              </p>
            )}
          </div>
        </footer>
      </article>
    </section>
  )
}

interface BubbleProps {
  role: ChatMessage['role']
  content: string
  /** Văn bản thay thế khi chưa có chữ nào (đang chờ chữ đầu tiên). */
  placeholder?: string
  streaming?: boolean
  unsent?: boolean
  /** Lời sửa câu của tin `USER`. */
  correction?: ChatCorrection | null
}

/** Bong bóng tin nhắn. Nội dung người dùng và AI luôn là văn bản thuần (`whitespace-pre-wrap`), không render Markdown/HTML. */
function Bubble({ role, content, placeholder, streaming = false, unsent = false, correction = null }: BubbleProps) {
  if (role === 'USER') {
    return (
      <div className="flex flex-col items-end gap-1">
        <div className="max-w-xl whitespace-pre-wrap break-words rounded-lg bg-primary px-4 py-2.5 font-body text-body-md text-on-primary">
          <span className="sr-only">{m.you}: </span>
          {content}
        </div>
        {unsent && <span className="font-body text-label-sm text-error">{m.unsent}</span>}
        {correction && !unsent && <CorrectionNote correction={correction} />}
      </div>
    )
  }
  return (
    <div className="flex max-w-2xl items-start gap-3">
      <span
        className="mt-0.5 flex size-8 shrink-0 items-center justify-center rounded-full bg-secondary-container text-on-secondary-container"
        aria-hidden="true"
      >
        <span className="material-symbols-outlined text-[18px]">smart_toy</span>
      </span>
      <div
        aria-busy={streaming || undefined}
        className="whitespace-pre-wrap break-words rounded-lg border border-outline-variant/60 bg-surface-container-low px-4 py-2.5 font-body text-body-md text-on-surface"
      >
        <span className="sr-only">{m.assistantName}: </span>
        {content === '' && placeholder ? (
          <span className="animate-pulse text-on-surface-variant">{placeholder}</span>
        ) : (
          content
        )}
      </div>
    </div>
  )
}

/** Ô sửa lỗi câu dưới bong bóng của người học (Q57). Văn bản thuần, không render Markdown/HTML. */
function CorrectionNote({ correction }: { correction: ChatCorrection }) {
  return (
    <div
      data-testid="chat-correction"
      className="flex max-w-xl flex-col gap-1 rounded-lg border border-outline-variant/80 bg-surface-container-low px-4 py-2.5"
    >
      <span className="flex items-center gap-1.5 font-label text-label-sm text-primary">
        <span className="material-symbols-outlined text-[16px]" aria-hidden="true">
          spellcheck
        </span>
        {m.correctionTitle}
        <span className="sr-only">:</span>
      </span>
      <p className="whitespace-pre-wrap break-words font-body text-body-md text-on-surface">{correction.corrected}</p>
      {correction.explanation && (
        <p className="whitespace-pre-wrap break-words font-body text-label-sm text-on-surface-variant">
          {correction.explanation}
        </p>
      )}
    </div>
  )
}
