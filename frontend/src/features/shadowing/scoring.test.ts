import { describe, expect, it } from 'vitest'

import {
  normalizeWords,
  pronunciationScore,
  scoreSentence,
  speedScore,
  totalScore,
} from '@/features/shadowing/scoring'

describe('normalizeWords', () => {
  it('bỏ dấu câu, chữ hoa, dấu nháy và tách gạch nối', () => {
    expect(normalizeWords("Good morning, everyone. Let's keep today's stand-up short!")).toEqual([
      'good', 'morning', 'everyone', 'lets', 'keep', 'todays', 'stand', 'up', 'short',
    ])
  })

  it('dấu nháy cong giống dấu nháy thẳng', () => {
    expect(normalizeWords('I’m here')).toEqual(normalizeWords("I'm here"))
  })

  it('đổi số, phần trăm và số thứ tự thành chữ', () => {
    expect(normalizeWords('grew by 15%')).toEqual(['grew', 'by', 'fifteen', 'percent'])
    expect(normalizeWords('around 6 on the 2nd day, 42 or 20')).toEqual([
      'around', 'six', 'on', 'the', 'second', 'day', 'forty', 'two', 'or', 'twenty',
    ])
    expect(normalizeWords('in 2026')).toEqual(['in', '2026'])
  })

  it('"OK" và "okay" là một từ', () => {
    expect(normalizeWords('OK')).toEqual(normalizeWords('okay'))
  })

  it('chuỗi rỗng hoặc chỉ có dấu câu ⇒ không có từ', () => {
    expect(normalizeWords('')).toEqual([])
    expect(normalizeWords(' ... !? ')).toEqual([])
  })
})

describe('pronunciationScore', () => {
  const reference = 'Could you make it a little less sweet than usual?'

  it('nói đúng hết (khác chữ hoa, dấu câu) ⇒ 100', () => {
    expect(pronunciationScore(reference, 'could you make it a little less sweet than usual')).toBe(100)
  })

  it('số do nhận dạng trả về khớp với chữ trong câu gốc', () => {
    expect(
      pronunciationScore(
        'Last month, the number of active users grew by about fifteen percent.',
        'last month the number of active users grew by about 15%',
      ),
    ).toBe(100)
  })

  it('thiếu từ ⇒ tỷ lệ từ khớp trên số từ câu gốc', () => {
    // 10 từ, nói được 8 từ đúng thứ tự.
    expect(pronunciationScore(reference, 'could you make it a little sweet than')).toBe(80)
  })

  it('nói sai một từ ⇒ trừ đúng một từ', () => {
    expect(pronunciationScore(reference, 'could you make it a little less sweat than usual')).toBe(90)
  })

  it('nói thừa từ cũng bị trừ: chia cho chuỗi dài hơn', () => {
    // 10 từ khớp trên 12 từ đã nói ⇒ 83,3 ⇒ 83.
    expect(pronunciationScore(reference, 'um could you make it a little less sweet than usual please')).toBe(83)
  })

  it('đúng từ nhưng sai thứ tự chỉ tính phần giữ thứ tự', () => {
    expect(pronunciationScore('one two three four', 'four three two one')).toBe(25)
  })

  it('không khớp từ nào hoặc transcript rỗng ⇒ 0', () => {
    expect(pronunciationScore(reference, 'hello world')).toBe(0)
    expect(pronunciationScore(reference, '')).toBe(0)
    expect(pronunciationScore('', '')).toBe(0)
  })
})

describe('speedScore', () => {
  it('đúng bằng hoặc lệch trong khoảng ±15% ⇒ 100', () => {
    expect(speedScore(5000, 5000)).toBe(100)
    expect(speedScore(5000, 5700)).toBe(100)
    expect(speedScore(5000, 4400)).toBe(100)
  })

  it('chậm hoặc nhanh gấp đôi trở lên ⇒ 0', () => {
    expect(speedScore(5000, 10000)).toBe(0)
    expect(speedScore(5000, 2500)).toBe(0)
    expect(speedScore(5000, 30000)).toBe(0)
  })

  it('trừ đều theo log2 của tỷ lệ, nhanh và chậm cùng tỷ lệ thì cùng điểm', () => {
    // log2(1.5) ≈ 0,585 ⇒ (1 - 0,585) / 0,8 ≈ 51,9%.
    expect(speedScore(4000, 6000)).toBe(52)
    expect(speedScore(6000, 4000)).toBe(52)
    // log2(1.25) ≈ 0,322 ⇒ 84,8%.
    expect(speedScore(4000, 5000)).toBe(85)
  })

  it('thời gian không hợp lệ ⇒ 0', () => {
    expect(speedScore(0, 5000)).toBe(0)
    expect(speedScore(5000, 0)).toBe(0)
    expect(speedScore(5000, Number.NaN)).toBe(0)
  })
})

describe('totalScore', () => {
  it('70% Phát âm + 30% Tốc độ, làm tròn', () => {
    expect(totalScore(100, 100)).toBe(100)
    expect(totalScore(90, 70)).toBe(84)
    expect(totalScore(83, 52)).toBe(74) // 58,1 + 15,6 = 73,7
    expect(totalScore(0, 0)).toBe(0)
  })
})

describe('scoreSentence', () => {
  it('trả đủ ba điểm nguyên 0–100', () => {
    const score = scoreSentence({
      reference: 'Is it within walking distance, or should I take a bus?',
      referenceMs: 3600,
      transcript: 'is it within walking distance or should I take the bus',
      spokenMs: 4800,
    })
    // 10/11 từ ⇒ 91; log2(4800/3600) ≈ 0,415 ⇒ 73; 0,7·91 + 0,3·73 = 85,6 ⇒ 86.
    expect(score).toEqual({ pronunciationScore: 91, speedScore: 73, totalScore: 86 })
    for (const value of Object.values(score)) {
      expect(Number.isInteger(value)).toBe(true)
    }
  })
})
