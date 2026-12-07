// Mục 3 cho Gemini: reasoning_effort + max_tokens 600, và mục 4 (usage khi stream).
import { post, stream, rateHeaders, short } from './lib.mjs';
import { GEMINI } from './gemini.mjs';

const SYS = 'You are Mia, a friendly English tutor roleplaying a waiter. Reply in 1-3 short sentences, then end with <suggestions>[{"en":"...","vi":"..."}]</suggestions> containing exactly 3 items.';
const msgs = [{ role: 'system', content: SYS }, { role: 'user', content: 'Hi! I want to practice ordering food at a restaurant.' }];
const cases = [];
for (const model of ['gemini-3.5-flash-lite', 'gemini-3.5-flash']) for (const e of [undefined, 'none', 'minimal', 'low']) cases.push([model, e]);
for (const [model, e] of cases) {
  const r = await post(`${GEMINI}/chat/completions`, { model, max_tokens: 600, messages: msgs, ...(e ? { reasoning_effort: e } : {}) });
  const c = r.body?.choices?.[0];
  console.log('\n###', model, 'effort=', e ?? '(mặc định)', '->', r.status, r.ms + 'ms');
  if (r.status !== 200) { console.log(short(r.body, 300)); continue; }
  console.log('finish', c.finish_reason, 'usage', JSON.stringify(r.body.usage));
  console.log('content:', short(c.message.content, 420).replace(/\n/g, ' '), '| đủ </suggestions>:', /<\/suggestions>/.test(c.message.content ?? ''));
}
for (const model of ['gemini-3.5-flash-lite', 'gemini-3.5-flash']) {
  const s = await stream(`${GEMINI}/chat/completions`, { model, max_tokens: 600, stream: true, stream_options: { include_usage: true }, reasoning_effort: 'low', messages: msgs });
  console.log('\nSTREAM', model, s.status, 'ttfb', s.ttfbMs, 'firstToken', s.firstTokenMs, 'total', s.totalMs, 'usage', JSON.stringify(s.usage), 'finish', s.finish, s.errorBody ? short(s.errorBody, 200) : '');
  const s2 = await stream(`${GEMINI}/chat/completions`, { model, max_tokens: 600, stream: true, reasoning_effort: 'low', messages: msgs });
  console.log('  không include_usage: usage', JSON.stringify(s2.usage), 'headers', JSON.stringify(rateHeaders(s2.headers)));
}
