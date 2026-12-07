/**
 * Chấm điểm một câu Shadowing (kiến trúc mục 9.5, PRD 4.8). Hàm thuần, không đọc thời gian hay trình duyệt.
 *
 * - **Phát âm**: tỷ lệ từ khớp giữa transcript nhận dạng được và câu gốc, sau khi chuẩn hóa. Số từ khớp là độ dài
 *   dãy con chung dài nhất (giữ đúng thứ tự từ), chia cho số từ của chuỗi dài hơn: thiếu từ hay nói thừa từ đều bị trừ.
 * - **Tốc độ**: so thời gian nói với độ dài câu mẫu ở 1.0x (`durationMs`). Lệch trong khoảng ±15% (theo tỷ lệ) được
 *   100 điểm; ngoài khoảng đó trừ đều theo log2 của tỷ lệ, tới 0 khi nhanh hoặc chậm gấp đôi.
 * - **Tổng**: trung bình có trọng số 70% Phát âm + 30% Tốc độ.
 *
 * Mọi điểm là số nguyên 0–100 (backend kiểm tra lại, API_DESCRIPTION mục 9.3).
 */

export interface SentenceScore {
  pronunciationScore: number
  speedScore: number
  totalScore: number
}

export const PRONUNCIATION_WEIGHT = 0.7
export const SPEED_WEIGHT = 0.3
/** Lệch tỷ lệ thời gian nói / thời gian mẫu trong khoảng này (log2) vẫn được 100 điểm Tốc độ: 2^0.2 ≈ ±15%. */
export const SPEED_TOLERANCE_LOG2 = 0.2
/** Lệch tới mức này (log2 = 1: nhanh hoặc chậm gấp đôi) thì 0 điểm Tốc độ. */
export const SPEED_ZERO_LOG2 = 1

const ONES = [
  'zero', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten',
  'eleven', 'twelve', 'thirteen', 'fourteen', 'fifteen', 'sixteen', 'seventeen', 'eighteen', 'nineteen',
]
const TENS = ['', '', 'twenty', 'thirty', 'forty', 'fifty', 'sixty', 'seventy', 'eighty', 'ninety']
const ORDINALS: Record<string, string> = {
  '1st': 'first', '2nd': 'second', '3rd': 'third', '4th': 'fourth', '5th': 'fifth',
  '6th': 'sixth', '7th': 'seventh', '8th': 'eighth', '9th': 'ninth', '10th': 'tenth',
}
/** Cách viết khác nhau của cùng một từ mà nhận dạng giọng nói hay trả về. */
const SPELLINGS: Record<string, string> = { ok: 'okay' }

/** 0–99 thành chữ ("15" ⇒ "fifteen", "42" ⇒ "forty two"); số lớn hơn giữ nguyên. */
function numberToWords(digits: string): string {
  const n = Number(digits)
  if (!Number.isInteger(n) || n > 99) return digits
  if (n < 20) return ONES[n]!
  const ones = n % 10
  return ones === 0 ? TENS[Math.floor(n / 10)]! : `${TENS[Math.floor(n / 10)]} ${ONES[ones]}`
}

/**
 * Chuẩn hóa câu thành danh sách từ để so khớp: chữ thường, bỏ dấu câu và dấu nháy (`let's` ⇒ `lets`), gạch nối
 * thành khoảng trắng (`stand-up` ⇒ `stand up`), số và `%` thành chữ (`15%` ⇒ `fifteen percent`).
 */
export function normalizeWords(text: string): string[] {
  const words = text
    .normalize('NFKD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[‘’ʼ']/g, '')
    .replace(/%/g, ' percent ')
    .replace(/[^a-z0-9]+/g, ' ')
    .trim()
    .split(' ')
    .filter(Boolean)
  return words.flatMap((word) => {
    const ordinal = ORDINALS[word]
    if (ordinal) return [ordinal]
    if (/^\d+$/.test(word)) return numberToWords(word).split(' ')
    return [SPELLINGS[word] ?? word]
  })
}

/** Độ dài dãy con chung dài nhất của hai dãy từ (quy hoạch động, O(n·m) với câu vài chục từ). */
function longestCommonSubsequence(a: string[], b: string[]): number {
  let previous = new Array<number>(b.length + 1).fill(0)
  for (const wordA of a) {
    const current = new Array<number>(b.length + 1).fill(0)
    for (let j = 1; j <= b.length; j++) {
      current[j] = wordA === b[j - 1] ? previous[j - 1]! + 1 : Math.max(previous[j]!, current[j - 1]!)
    }
    previous = current
  }
  return previous[b.length]!
}

function clampScore(value: number): number {
  return Math.min(100, Math.max(0, Math.round(value)))
}

/** Điểm Phát âm 0–100 của `transcript` so với câu gốc `reference`. */
export function pronunciationScore(reference: string, transcript: string): number {
  const expected = normalizeWords(reference)
  const spoken = normalizeWords(transcript)
  const longest = Math.max(expected.length, spoken.length)
  if (longest === 0) return 0
  return clampScore((100 * longestCommonSubsequence(expected, spoken)) / longest)
}

/** Điểm Tốc độ 0–100: `spokenMs` là thời gian người học nói, `referenceMs` là độ dài câu mẫu ở 1.0x. */
export function speedScore(referenceMs: number, spokenMs: number): number {
  if (!(referenceMs > 0) || !(spokenMs > 0)) return 0
  const deviation = Math.abs(Math.log2(spokenMs / referenceMs))
  if (deviation <= SPEED_TOLERANCE_LOG2) return 100
  return clampScore((100 * (SPEED_ZERO_LOG2 - deviation)) / (SPEED_ZERO_LOG2 - SPEED_TOLERANCE_LOG2))
}

export function totalScore(pronunciation: number, speed: number): number {
  return clampScore(PRONUNCIATION_WEIGHT * pronunciation + SPEED_WEIGHT * speed)
}

export interface ScoreInput {
  /** Câu gốc tiếng Anh. */
  reference: string
  /** Độ dài câu mẫu ở tốc độ 1.0x (ms). */
  referenceMs: number
  /** Văn bản nhận dạng được. */
  transcript: string
  /** Thời gian nói đo được (ms). */
  spokenMs: number
}

export function scoreSentence({ reference, referenceMs, transcript, spokenMs }: ScoreInput): SentenceScore {
  const pronunciation = pronunciationScore(reference, transcript)
  const speed = speedScore(referenceMs, spokenMs)
  return { pronunciationScore: pronunciation, speedScore: speed, totalScore: totalScore(pronunciation, speed) }
}
