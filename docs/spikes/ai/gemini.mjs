// Gemini qua cổng tương thích OpenAI. Key do proxy gắn vào header.
import { post, stream, rateHeaders, short } from './lib.mjs';

export const GEMINI = 'https://generativelanguage.googleapis.com/v1beta/openai';
if (import.meta.url === `file://${process.argv[1]}`) {
  const l = await fetch(`${GEMINI}/models`);
  const j = await l.json();
  console.log('models:', l.status, (j.data ?? []).map((m) => m.id.replace('models/', '')).filter((x) => /flash/.test(x)).join(', '));
  const cands = process.argv.slice(2).length ? process.argv.slice(2) : ['gemini-3.5-flash', 'gemini-3.5-flash-lite', 'gemini-3.1-flash-lite', 'gemini-2.5-flash'];
  for (const model of cands) {
    for (let i = 0; i < 2; i++) {
      const r = await post(`${GEMINI}/chat/completions`, { model, max_tokens: 50, messages: [{ role: 'user', content: 'Say hi in 3 words.' }] });
      console.log(model, '->', r.status, r.ms + 'ms', JSON.stringify(rateHeaders(r.headers)), short(r.status === 200 ? { c: r.body.choices[0].message.content, fin: r.body.choices[0].finish_reason, u: r.body.usage } : r.body, 350));
      if (r.status === 200) break;
      await new Promise((s) => setTimeout(s, 3000));
    }
  }
}
