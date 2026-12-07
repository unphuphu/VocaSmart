# Tập lệnh spike AI (Task 42)

Mã thử bỏ đi, **không** thuộc build chính và không merge vào `backend/`. Giữ lại để chạy lại khi nhà cung cấp đổi điều khoản hoặc model. Kết quả ghi ở `docs/TECH_ARCHITECTURE.md` mục 8 và `docs/PLAN.md` Task 42.

Không có file nào chứa key hay Account ID. Key do `.env` hoặc proxy của môi trường cung cấp; Cloudflare cần `AI_CLOUDFLARE_ACCOUNT_ID` trong môi trường.

Cách chạy (Node 22, các script dùng `fetch` thuần):

```bash
set -a; source ../../../.env; set +a        # nếu chạy trên máy dev có key thật
# Nếu có header Authorization do proxy gắn sẵn thì không cần bước trên; đặt NODE_USE_ENV_PROXY=1 khi đi qua proxy.
node reasoning.mjs      # mức suy luận + max_tokens 600 (Groq)
node gemini-reasoning.mjs
node stream.mjs [lọc]   # usage khi stream, độ trễ token đầu/tổng
node abort.mjs          # hủy stream giữa chừng
node ratelimit.mjs rpm|tpm|otpm|stream   # cố ý gây 429 trên Groq (tốn ~vài chục request)
node gemini-429.mjs gemini-3.5-flash-lite  # N=25 để gây 429
node cloudflare.mjs     # endpoint, Neurons, danh sách model
node jsonmode.mjs       # response_format json_object / json_schema
node quality.mjs [lọc]  # dịch Anh-Việt, Việt-Anh, mở đầu hội thoại (≈12 request mỗi model)
node cf-chunks.mjs      # chunk SSE thô của Cloudflare
```

`spring-ai/` là module Maven riêng (Boot 4.1.3, Spring AI 2.0.3): `mvn -DskipTests package && java -jar target/ai-spike-0.jar`. Nó dùng khóa giả `proxy-injected`; khi chạy bằng key thật hãy thay bằng biến môi trường. Mỗi lần chạy tiêu hao hạn mức free (Groq 200.000 token/ngày mỗi model, Gemini Flash chỉ 5 RPM, Cloudflare 10.000 Neurons/ngày), nên chạy ít.
