// Soi các chunk SSE thô của Cloudflare (tìm chunk có content không phải chuỗi, làm Spring AI/OpenAI SDK báo "content is invalid").
import { cfBase } from './lib.mjs';

const r = await fetch(`${cfBase()}/v1/chat/completions`, {
  method: 'POST',
  headers: { 'content-type': 'application/json' },
  body: JSON.stringify({ model: '@cf/meta/llama-3.3-70b-instruct-fp8-fast', stream: true, max_tokens: 600, stream_options: { include_usage: true }, messages: [{ role: 'user', content: 'Name two fruits.' }] }),
});
const lines = (await r.text()).split('\n').filter((l) => l.startsWith('data:'));
console.log('số chunk:', lines.length);
console.log('3 chunk đầu:\n' + lines.slice(0, 3).join('\n').slice(0, 900));
for (const l of lines) if (/"content":(?!")/.test(l)) console.log('CHUNK content không phải chuỗi:', l.slice(0, 300));
