// Ghi lại thân và header của 429 Gemini (gọi tới khi gặp 429, tối đa 3 lần gọi mỗi model).
import { post, stream } from './lib.mjs';
import { GEMINI } from './gemini.mjs';

for (const model of process.argv.slice(2)) {
  for (let i = 0; i < Number(process.env.N ?? 3); i++) {
    const r = await post(`${GEMINI}/chat/completions`, { model, max_tokens: 5, reasoning_effort: model.includes('lite') ? 'minimal' : 'none', messages: [{ role: 'user', content: 'hi' }] });
    console.log(model, i, r.status, r.ms + 'ms');
    if (r.status === 429) {
      const h = Object.fromEntries(Object.entries(r.headers).filter(([k]) => !/^(set-cookie|alt-svc)$/.test(k)));
      console.log('headers:', JSON.stringify(h));
      console.log('body:', JSON.stringify(r.body, null, 1));
      const s = await stream(`${GEMINI}/chat/completions`, { model, max_tokens: 5, stream: true, messages: [{ role: 'user', content: 'hi' }] });
      console.log('stream:', s.status, s.errorBody?.slice(0, 300));
      break;
    }
  }
}
