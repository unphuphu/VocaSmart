// Mục 4 và 6: usage khi stream, hủy stream giữa chừng, độ trễ token đầu / tổng.
import { GROQ, cfBase, stream, post, rateHeaders } from './lib.mjs';

const messages = [
  { role: 'system', content: 'You are Mia, an English tutor. Reply in 2-3 short sentences.' },
  { role: 'user', content: 'Tell me about your favourite season and why.' },
];
const targets = [
  ['groq gpt-oss-120b', `${GROQ}/chat/completions`, { model: 'openai/gpt-oss-120b', reasoning_effort: 'low' }],
  ['groq qwen3.8-27b', `${GROQ}/chat/completions`, { model: 'qwen/qwen3.8-27b' }],
  ['groq gpt-oss-20b', `${GROQ}/chat/completions`, { model: 'openai/gpt-oss-20b', reasoning_effort: 'low' }],
];
if (process.env.AI_CLOUDFLARE_ACCOUNT_ID) {
  targets.push(['cf llama-3.3-70b (native)', `${cfBase()}/run/@cf/meta/llama-3.3-70b-instruct-fp8-fast`, {}]);
  targets.push(['cf gpt-oss-120b (openai)', `${cfBase()}/v1/chat/completions`, { model: '@cf/openai/gpt-oss-120b', reasoning_effort: 'low' }],
  ['cf llama-3.3-70b (openai)', `${cfBase()}/v1/chat/completions`, { model: '@cf/meta/llama-3.3-70b-instruct-fp8-fast' }]);
}

for (const [name, url, extra] of targets.filter(([n]) => !process.argv[2] || n.includes(process.argv[2]))) {
  console.log('\n###', name);
  for (const opts of [{ include_usage: true }, null]) {
    const body = { messages, max_tokens: 300, stream: true, ...extra, ...(opts ? { stream_options: opts } : {}) };
    try {
      const r = await stream(url, body);
      console.log(opts ? 'stream_options.include_usage=true' : 'không có stream_options', '->', r.status,
        'ttfb', r.ttfbMs, 'firstToken', r.firstTokenMs, 'total', r.totalMs, 'events', r.events, 'finish', r.finish,
        'usage', JSON.stringify(r.usage), r.errorBody ? 'ERR ' + r.errorBody.slice(0, 300) : '');
      if (!opts) console.log('  rate headers:', JSON.stringify(rateHeaders(r.headers)));
    } catch (e) { console.log('lỗi', e.message); }
  }
}
