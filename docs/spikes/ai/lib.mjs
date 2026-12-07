// Tiện ích dùng chung cho các tập lệnh spike AI (Task 42). Không chứa key hay Account ID.
// Chạy: NODE_USE_ENV_PROXY=1 node <script>.mjs  (proxy của môi trường tự gắn header Authorization)
// Cloudflare cần AI_CLOUDFLARE_ACCOUNT_ID trong môi trường.

export const GROQ = 'https://api.groq.com/openai/v1';
export const cfBase = () => {
  const id = process.env.AI_CLOUDFLARE_ACCOUNT_ID;
  if (!id) throw new Error('Thiếu AI_CLOUDFLARE_ACCOUNT_ID');
  return `https://api.cloudflare.com/client/v4/accounts/${id}/ai`;
};

/** Gọi POST JSON, trả { status, headers, ms, body } (body đã parse nếu là JSON). */
export async function post(url, payload, extraHeaders = {}) {
  const t0 = performance.now();
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...extraHeaders },
    body: JSON.stringify(payload),
  });
  const text = await res.text();
  const ms = Math.round(performance.now() - t0);
  let body = text;
  try { body = JSON.parse(text); } catch { /* giữ nguyên text */ }
  return { status: res.status, headers: Object.fromEntries(res.headers), ms, body };
}

/** Header liên quan hạn mức. */
export function rateHeaders(h) {
  return Object.fromEntries(Object.entries(h).filter(([k]) => /ratelimit|retry-after|quota|x-groq-region/i.test(k)));
}

/** Stream SSE kiểu OpenAI. Trả về { status, headers, ttfbMs, firstTokenMs, totalMs, text, events, usage, finish }.
 *  abortAfterChars: nếu đặt, hủy kết nối khi đã nhận đủ số ký tự. */
export async function stream(url, payload, { abortAfterChars, extraHeaders = {} } = {}) {
  const ac = new AbortController();
  const t0 = performance.now();
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...extraHeaders },
    body: JSON.stringify(payload),
    signal: ac.signal,
  });
  const out = { status: res.status, headers: Object.fromEntries(res.headers), ttfbMs: Math.round(performance.now() - t0), text: '', events: 0, usage: null, finish: null, firstTokenMs: null, aborted: false, raw: [] };
  if (!res.ok) { out.errorBody = await res.text(); out.totalMs = Math.round(performance.now() - t0); return out; }
  const dec = new TextDecoder();
  let buf = '';
  try {
    for await (const chunk of res.body) {
      buf += dec.decode(chunk, { stream: true });
      let i;
      while ((i = buf.indexOf('\n\n')) >= 0) {
        const ev = buf.slice(0, i); buf = buf.slice(i + 2);
        for (const line of ev.split('\n')) {
          if (!line.startsWith('data:')) continue;
          const data = line.slice(5).trim();
          if (data === '[DONE]') { out.done = true; continue; }
          let j; try { j = JSON.parse(data); } catch { continue; }
          out.events++;
          if (out.raw.length < 3 || j.usage) out.raw.push(j);
          const ch = j.choices?.[0];
          const delta = ch?.delta?.content;
          if (delta) {
            if (out.firstTokenMs === null) out.firstTokenMs = Math.round(performance.now() - t0);
            out.text += delta;
          }
          if (ch?.finish_reason) out.finish = ch.finish_reason;
          if (j.usage) out.usage = j.usage;
          if (j.x_groq?.usage) out.usage = out.usage ?? j.x_groq.usage;
          if (abortAfterChars && out.text.length >= abortAfterChars) { out.aborted = true; ac.abort(); throw new Error('abort'); }
        }
      }
    }
  } catch (e) { if (!out.aborted) throw e; }
  out.totalMs = Math.round(performance.now() - t0);
  return out;
}

export const short = (s, n = 300) => (typeof s === 'string' ? s : JSON.stringify(s)).slice(0, n);
