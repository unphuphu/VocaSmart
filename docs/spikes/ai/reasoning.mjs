// Mục 3: mức suy luận + max_tokens 600 với câu trả lời 1-3 câu + khối <suggestions>.
import { GROQ, post, rateHeaders, short } from './lib.mjs';

const SYS = 'You are Mia, a friendly English tutor roleplaying a waiter. Reply in 1-3 short sentences, then end with <suggestions>[{"en":"...","vi":"..."}]</suggestions> containing exactly 3 items.';
const USER = 'Hi! I want to practice ordering food at a restaurant.';

const cases = [
  ['openai/gpt-oss-120b', {}],
  ['openai/gpt-oss-120b', { reasoning_effort: 'low' }],
  ['openai/gpt-oss-120b', { reasoning_effort: 'low', include_reasoning: false }],
  ['openai/gpt-oss-120b', { reasoning_effort: 'low', reasoning_format: 'hidden' }],
  ['openai/gpt-oss-20b', { reasoning_effort: 'low' }],
  ['qwen/qwen3.8-27b', {}],
  ['qwen/qwen3.8-27b', { reasoning_effort: 'none' }],
  ['qwen/qwen3.8-27b', { reasoning_effort: 'low' }],
];
for (const [model, extra] of cases) {
  const r = await post(`${GROQ}/chat/completions`, { model, max_tokens: 600, messages: [{ role: 'system', content: SYS }, { role: 'user', content: USER }], ...extra });
  const m = r.body?.choices?.[0];
  console.log('\n###', model, JSON.stringify(extra), '->', r.status, r.ms + 'ms');
  if (r.status !== 200) { console.log(short(r.body, 400)); continue; }
  console.log('finish:', m.finish_reason, '| usage:', JSON.stringify({ p: r.body.usage.prompt_tokens, c: r.body.usage.completion_tokens, r: r.body.usage.completion_tokens_details?.reasoning_tokens }));
  console.log('content:', short(m.message.content, 500).replace(/\n/g, ' '));
  console.log('reasoning chars:', m.message.reasoning?.length ?? 0, '| has </suggestions>:', /<\/suggestions>/.test(m.message.content ?? ''));
}
