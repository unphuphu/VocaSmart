import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState } from 'react'

import {
  createConversation,
  deleteConversation,
  fetchConversation,
  fetchConversations,
  fetchSuggestedTopics,
  sendChatMessage,
  streamError,
  type ChatCorrection,
  type ChatSuggestion,
} from '@/features/chat/api'
import { dashboardKeys } from '@/features/dashboard/hooks'
import { ApiError, NETWORK_ERROR } from '@/lib/api/client'

export const chatKeys = {
  all: ['chat'] as const,
  topics: ['chat', 'topics'] as const,
  conversations: ['chat', 'conversations'] as const,
  conversationsPage: (page: number) => ['chat', 'conversations', page] as const,
  conversation: (id: string) => ['chat', 'conversation', id] as const,
}

export function useSuggestedTopics() {
  return useQuery({
    queryKey: chatKeys.topics,
    queryFn: ({ signal }) => fetchSuggestedTopics(signal),
    // Chủ đề gợi ý chỉ để chọn nhanh, không cần tải lại mỗi lần quay về trang.
    staleTime: 5 * 60_000,
  })
}

export function useConversations(page: number) {
  return useQuery({
    queryKey: chatKeys.conversationsPage(page),
    queryFn: ({ signal }) => fetchConversations(page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useConversation(id: string | undefined) {
  return useQuery({
    queryKey: chatKeys.conversation(id ?? ''),
    queryFn: ({ signal }) => fetchConversation(id!, signal),
    enabled: id !== undefined,
  })
}

/** Bắt đầu hội thoại tốn 1 lượt chat (PRD 4.6). Chi tiết trả về được nhét vào cache để màn hội thoại hiện ngay. */
export function useCreateConversation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (topicInput: string) => createConversation(topicInput),
    onSuccess: (detail) => {
      queryClient.setQueryData(chatKeys.conversation(detail.id), detail)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: chatKeys.conversations }),
        queryClient.invalidateQueries({ queryKey: dashboardKeys.all, refetchType: 'none' }),
      ])
    },
  })
}

export function useDeleteConversation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => deleteConversation(id),
    onSuccess: (_data, id) => {
      queryClient.removeQueries({ queryKey: chatKeys.conversation(id) })
      return queryClient.invalidateQueries({ queryKey: chatKeys.conversations })
    },
  })
}

export type ChatStreamPhase = 'idle' | 'streaming' | 'error'

export interface ChatStreamState {
  phase: ChatStreamPhase
  /** Tin người dùng đang gửi (hiện ngay, trước khi server lưu). */
  userContent: string | null
  /** Phần trả lời của AI đã nhận. Bị bỏ khi lỗi giữa chừng vì server không lưu tin dở. */
  text: string
  /** Lời sửa câu người dùng vừa gửi (Q57); `null` khi câu đúng hoặc chưa nhận. */
  correction: ChatCorrection | null
  /** Gợi ý của lượt vừa xong; `null` khi chưa nhận. */
  suggestions: ChatSuggestion[] | null
  error: unknown
  /** Số lượt chat còn lại hôm nay nếu event `done` có báo; `null` khi chưa biết. */
  remainingToday: number | null
}

const IDLE: ChatStreamState = {
  phase: 'idle',
  userContent: null,
  text: '',
  correction: null,
  suggestions: null,
  error: null,
  remainingToday: null,
}

/**
 * Gửi tin và nhận câu trả lời dần qua SSE (kiến trúc 8.4). Server chỉ lưu khi hoàn tất, nên:
 * - lỗi (HTTP, `event: error`, mất kết nối, stream đóng mà không có `done`) ⇒ `phase: 'error'`, bỏ phần dở,
 *   `send` trả `false` để màn hình giữ nội dung đã nhập;
 * - xong ⇒ tải lại hội thoại và danh sách rồi mới trả `true`, lúc đó tin đã nằm trong dữ liệu truy vấn.
 * Rời trang hoặc đổi hội thoại thì hủy request để backend hủy lời gọi tới nhà cung cấp AI.
 */
export function useChatStream(conversationId: string) {
  const queryClient = useQueryClient()
  const [state, setState] = useState<ChatStreamState>(IDLE)
  const controllerRef = useRef<AbortController | null>(null)
  const remainingRef = useRef<number | null>(null)

  useEffect(() => () => controllerRef.current?.abort(), [])

  const send = useCallback(
    async (content: string): Promise<boolean> => {
      controllerRef.current?.abort()
      const controller = new AbortController()
      controllerRef.current = controller
      setState({ ...IDLE, phase: 'streaming', userContent: content, remainingToday: remainingRef.current })

      try {
        let finished = false
        for await (const event of sendChatMessage(conversationId, content, controller.signal)) {
          if (event.type === 'delta') {
            setState((current) => ({ ...current, text: current.text + event.text }))
          } else if (event.type === 'correction') {
            setState((current) => ({ ...current, correction: event.correction }))
          } else if (event.type === 'suggestions') {
            setState((current) => ({ ...current, suggestions: event.suggestions }))
          } else if (event.type === 'error') {
            throw streamError(event.code)
          } else if (event.type === 'done') {
            finished = true
            if (event.remainingToday !== null) remainingRef.current = event.remainingToday
          }
        }
        if (!finished) throw new ApiError(0, NETWORK_ERROR)

        await Promise.all([
          queryClient.invalidateQueries({ queryKey: chatKeys.conversation(conversationId) }),
          queryClient.invalidateQueries({ queryKey: chatKeys.conversations }),
          queryClient.invalidateQueries({ queryKey: dashboardKeys.all, refetchType: 'none' }),
        ])
        if (controller.signal.aborted) return false
        setState({ ...IDLE, remainingToday: remainingRef.current })
        return true
      } catch (error) {
        if (controller.signal.aborted) return false
        setState({ ...IDLE, phase: 'error', userContent: content, error, remainingToday: remainingRef.current })
        return false
      }
    },
    [conversationId, queryClient],
  )

  return { state, send }
}
