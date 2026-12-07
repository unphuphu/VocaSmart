import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  isAbortError,
  pickEnglishVoice,
  playSentence,
  RecognitionError,
  recognitionSupported,
  startRecognition,
} from '@/lib/speech'
import { FakeAudio, FakeRecognition, FakeUtterance, fakeSpeechSynthesis } from '@/test/speechFakes'

const flush = () => new Promise((resolve) => setTimeout(resolve, 0))

function stubSynthesis(voices: { lang: string; name: string }[] = []) {
  const synth = fakeSpeechSynthesis(voices)
  vi.stubGlobal('speechSynthesis', synth)
  vi.stubGlobal('SpeechSynthesisUtterance', FakeUtterance)
  return synth
}

beforeEach(() => {
  FakeAudio.reset()
  FakeRecognition.reset()
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('pickEnglishVoice', () => {
  const voice = (lang: string, name: string) => ({ lang, name }) as SpeechSynthesisVoice

  it('ưu tiên giọng en-US của Google hoặc Microsoft', () => {
    const google = voice('en-US', 'Google US English')
    expect(pickEnglishVoice([voice('vi-VN', 'Google Tiếng Việt'), voice('en-US', 'Samantha'), google])).toBe(google)
  })

  it('không có thì lấy giọng en-US đầu tiên, không có en-US thì không chọn', () => {
    const samantha = voice('en_US', 'Samantha')
    expect(pickEnglishVoice([voice('en-GB', 'Daniel'), samantha])).toBe(samantha)
    expect(pickEnglishVoice([voice('en-GB', 'Google UK English')])).toBeUndefined()
  })
})

describe('playSentence', () => {
  it('phát mp3 với playbackRate và giữ cao độ, xong thì resolve "audio"', async () => {
    vi.stubGlobal('Audio', FakeAudio)
    const onTime = vi.fn()
    const playback = playSentence(
      { audioUrl: '/audio/shadowing/office-1/01.mp3', text: 'Hello.' },
      { rate: 0.75, signal: new AbortController().signal, onTime },
    )
    await flush()
    const audio = FakeAudio.last()!
    expect(audio.src).toBe('/audio/shadowing/office-1/01.mp3')
    expect(audio.playbackRate).toBe(0.75)
    expect(audio.preservesPitch).toBe(true)

    audio.currentTime = 1.5
    audio.ontimeupdate?.()
    expect(onTime).toHaveBeenCalledWith(1500)

    playback.setRate(1.25)
    expect(audio.playbackRate).toBe(1.25)

    audio.finish()
    await expect(playback.done).resolves.toBe('audio')
  })

  it('mp3 lỗi ⇒ đọc bằng giọng trình duyệt cùng tốc độ', async () => {
    vi.stubGlobal('Audio', FakeAudio)
    FakeAudio.failLoading = true
    const synth = stubSynthesis([{ lang: 'en-US', name: 'Microsoft Aria' }])
    const onFallback = vi.fn()
    const playback = playSentence(
      { audioUrl: '/audio/missing.mp3', text: 'Hello there.' },
      { rate: 1.25, signal: new AbortController().signal, onFallback },
    )
    await flush()
    expect(onFallback).toHaveBeenCalledTimes(1)
    const utterance = synth.spoken[0]!
    expect(utterance).toMatchObject({ text: 'Hello there.', lang: 'en-US', rate: 1.25, voice: { name: 'Microsoft Aria' } })

    utterance.onend?.()
    await expect(playback.done).resolves.toBe('synthesis')
  })

  it('không có audioUrl ⇒ dùng giọng trình duyệt ngay', async () => {
    const synth = stubSynthesis()
    const playback = playSentence({ audioUrl: null, text: 'Hi.' }, { rate: 1, signal: new AbortController().signal })
    await flush()
    synth.spoken[0]!.onend?.()
    await expect(playback.done).resolves.toBe('synthesis')
  })

  it('hủy ⇒ dừng mp3 và reject AbortError', async () => {
    vi.stubGlobal('Audio', FakeAudio)
    const controller = new AbortController()
    const playback = playSentence({ audioUrl: '/a.mp3', text: 'Hi.' }, { rate: 1, signal: controller.signal })
    await flush()
    controller.abort()
    const error = await playback.done.catch((e: unknown) => e)
    expect(isAbortError(error)).toBe(true)
    expect(FakeAudio.last()!.pause).toHaveBeenCalled()
  })

  it('mp3 lỗi và trình duyệt không có giọng đọc ⇒ reject', async () => {
    vi.stubGlobal('Audio', FakeAudio)
    FakeAudio.failLoading = true
    const playback = playSentence({ audioUrl: '/a.mp3', text: 'Hi.' }, { rate: 1, signal: new AbortController().signal })
    await expect(playback.done).rejects.toThrow()
  })
})

describe('startRecognition', () => {
  it('trình duyệt không hỗ trợ ⇒ lỗi unsupported', async () => {
    expect(recognitionSupported()).toBe(false)
    await expect(startRecognition().result).rejects.toMatchObject({ code: 'unsupported' })
  })

  it('nhận văn bản en-US và đo thời gian từ lúc bắt đầu tới lúc hết giọng', async () => {
    vi.stubGlobal('webkitSpeechRecognition', FakeRecognition)
    expect(recognitionSupported()).toBe(true)
    let clock = 1000
    const session = startRecognition({ now: () => clock })
    const recognition = FakeRecognition.last()!
    expect(recognition).toMatchObject({ lang: 'en-US', continuous: false, interimResults: false })
    expect(recognition.start).toHaveBeenCalled()

    recognition.onaudiostart?.()
    clock = 1400
    recognition.onspeechstart?.()
    clock = 5400
    recognition.onresult?.({
      resultIndex: 0,
      results: [Object.assign([{ transcript: ' good morning ' }], { isFinal: true })],
    })
    recognition.onspeechend?.()
    clock = 6500
    recognition.onend?.()

    await expect(session.result).resolves.toEqual({ transcript: 'good morning', spokenMs: 4000 })
  })

  it.each([
    ['not-allowed', 'not-allowed'],
    ['service-not-allowed', 'not-allowed'],
    ['audio-capture', 'audio-capture'],
    ['network', 'network'],
    ['language-not-supported', 'failed'],
  ])('lỗi "%s" ⇒ mã %s', async (error, code) => {
    vi.stubGlobal('SpeechRecognition', FakeRecognition)
    const session = startRecognition()
    FakeRecognition.last()!.fail(error)
    const failure = await session.result.catch((e: unknown) => e)
    expect(failure).toBeInstanceOf(RecognitionError)
    expect(failure).toMatchObject({ code })
  })

  it('không nói gì ⇒ no-speech', async () => {
    vi.stubGlobal('SpeechRecognition', FakeRecognition)
    const session = startRecognition()
    FakeRecognition.last()!.onend?.()
    await expect(session.result).rejects.toMatchObject({ code: 'no-speech' })
  })

  it('hủy ⇒ aborted', async () => {
    vi.stubGlobal('SpeechRecognition', FakeRecognition)
    const session = startRecognition()
    session.abort()
    await expect(session.result).rejects.toMatchObject({ code: 'aborted' })
  })
})
