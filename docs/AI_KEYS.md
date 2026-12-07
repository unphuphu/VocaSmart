# Hướng dẫn lấy API key AI (v1.1)

> Liên quan: kiến trúc mục 8.2, 8.6, 13.7 và quyết định Q49, Q50. Chỉ dùng gói **free không cần thẻ tín dụng**.
> File này **không bao giờ chứa key**. Key chỉ nằm ở hai nơi: file `.env` trên máy anh và biến môi trường trên Render (khi phát hành).

## 1. Chỗ lưu key

1. Ở thư mục gốc repo, sao chép `.env.example` thành `.env`:
   ```bash
   cp .env.example .env
   ```
2. Điền từng key vào `.env` theo các bước ở mục 2. `.env` đã có trong `.gitignore` nên Git bỏ qua; chạy `git status` để chắc chắn `.env` không hiện ra.
3. Lưu thêm một bản trong trình quản lý mật khẩu (Bitwarden, 1Password, trình quản lý của trình duyệt...) để không mất khi đổi máy.
4. Không dán key vào chat với AI, issue, PR, ảnh chụp màn hình. Lỡ lộ thì vào trang của nhà cung cấp **xóa key đó và tạo key mới**.

Dùng key khi chạy local:
```bash
# Backend (Git Bash): nạp .env vào biến môi trường rồi chạy
set -a; source .env; set +a
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Script tạo âm thanh Shadowing (Node 22)
cd frontend && node --env-file=../.env scripts/generate-shadowing-audio.mjs
```

Trên Render: xem mục 6 (đặt biến khi phát hành v1.1).

## 2. Lấy key, theo thứ tự nên làm

**Không dùng Mistral** (Q55): gói Free Mode không cho gọi API, phải bật Pay-as-you-go có thẻ. Nếu đã tạo key Mistral thì có thể xóa.

Giao diện các trang có thể đổi; nếu không thấy đúng tên nút, tìm mục "API keys" trong trang quản lý.

| # | Dịch vụ | Dùng cho | Biến trong `.env` |
|---|---|---|---|
| 1 | Unreal Speech | Âm thanh mẫu Shadowing (Task 38, cần sớm nhất) | `UNREAL_SPEECH_API_KEY` |
| 2 | Groq | Chat (chính) | `AI_GROQ_API_KEY` |
| 3 | Google AI Studio | Dịch, mở đầu hội thoại | `AI_GEMINI_API_KEY` |
| 4 | Cloudflare Workers AI | Dự phòng cuối cho chat và dịch | `AI_CLOUDFLARE_ACCOUNT_ID`, `AI_CLOUDFLARE_API_TOKEN` |
| 5 | NVIDIA NIM | Chỉ dev | `AI_NVIDIA_API_KEY` |

### 2.1. Unreal Speech
1. Vào `unrealspeech.com`, đăng ký gói Free (không nhập thẻ; nếu bị đòi thẻ thì dừng và báo lại).
2. Trong dashboard, mở mục API key, sao chép key vào `UNREAL_SPEECH_API_KEY`.
3. Ghi lại: hạn mức ký tự mỗi tháng, gói free có yêu cầu ghi nguồn ("attribution") không, có cho dùng phi thương mại không.

### 2.2. Groq
1. Vào `console.groq.com`, đăng nhập (Google/GitHub/email).
2. **API Keys** → **Create API Key**, đặt tên `vocasmart`, sao chép ngay (chỉ hiện một lần) vào `AI_GROQ_API_KEY`.
3. Mở **Settings → Limits**: ghi lại RPM, RPD, TPM, TPD của `gpt-oss-120b`, `gpt-oss-20b`, `qwen/qwen3.8-27b` (từ 14/12/2026 dự kiến giảm còn 10 RPM / 100 RPD mỗi model).

### 2.3. Google AI Studio (Gemini)
1. Vào `aistudio.google.com`, đăng nhập tài khoản Google.
2. **Get API key** → **Create API key** (tạo trong một project mới, ví dụ `vocasmart`), sao chép vào `AI_GEMINI_API_KEY`.
3. **Không bật Billing** cho project này (bật billing sẽ chuyển sang gói trả phí).
4. Model dùng: `gemini-3.5-flash-lite` và `gemini-3.5-flash` (các bản 2.5 đã đóng với người dùng mới). Hạn mức đã đo ở spike Task 42 (mục 3); xem thêm trang rate limit của project.

### 2.4. Cloudflare Workers AI
1. Vào `dash.cloudflare.com`, đăng ký tài khoản Free.
2. **Account ID**: ở trang tổng quan tài khoản (cột bên phải, hoặc mục Workers & Pages) → sao chép vào `AI_CLOUDFLARE_ACCOUNT_ID`.
3. **API token**: biểu tượng tài khoản → **My Profile → API Tokens → Create Token** → chọn mẫu **Workers AI** (hoặc Custom token với quyền *Account → Workers AI → Read* và *Edit*) → giới hạn vào tài khoản của anh → tạo, sao chép vào `AI_CLOUDFLARE_API_TOKEN`.
4. Gói free: 10.000 Neurons/ngày, reset 0h UTC.

### 2.5. NVIDIA NIM (chỉ dev)
1. Vào `build.nvidia.com`, đăng nhập/tham gia NVIDIA Developer Program (có thể phải xác minh số điện thoại).
2. Mở một model bất kỳ → **Get API Key** → sao chép vào `AI_NVIDIA_API_KEY`.
3. Điều khoản chỉ cho thử nghiệm: **không đặt key này trên Render**.

## 3. Ghi lại hạn mức (không ghi key)

Điền sau khi đăng ký, rồi gửi lại cho Claude để chốt cấu hình ở spike Task 42.

| Dịch vụ | Model | RPM | RPD | Token/phút | Token/ngày hoặc tháng | Reset (cửa sổ trượt / 0h UTC / đầu tháng) | Dữ liệu dùng để huấn luyện? |
|---|---|---|---|---|---|---|---|
| Groq | `openai/gpt-oss-120b` | 30 | 1.000 | 8.000 | 200.000/ngày | Cửa sổ trượt (60 giây / 24 giờ từ request đầu) | Chưa rõ |
| Groq | `qwen/qwen3.8-27b` | 30 | 1.000 | 8.000 (và **1.000 token đầu ra/phút**, đo được) | 200.000/ngày | như trên | Chưa rõ |
| Groq | `openai/gpt-oss-20b` | 30 | 1.000 | 8.000 | 200.000/ngày | như trên | Chưa rõ |
| Groq | `whisper-large-v3(-turbo)` (để sau, Q53) | 20 | 2.000 | — | 28.800 giây âm thanh/ngày | như trên | Chưa rõ |
| Gemini | `gemini-3.5-flash-lite` | **15** (đo được) | chưa chạm | chưa rõ | chưa rõ | Theo tài liệu Google: 0h giờ Pacific (khoảng 15h VN); chưa tự kiểm chứng | Gói free của Gemini API có thể dùng nội dung để cải thiện dịch vụ (kiến trúc 8.7) |
| Gemini | `gemini-3.5-flash` | **5** (đo được; tính hạn mức theo model `gemini-3.6-flash`) | chưa chạm | chưa rõ | chưa rõ | như trên | như trên |
| Cloudflare | `@cf/openai/gpt-oss-120b` (chat/dịch), `@cf/meta/llama-3.3-70b-instruct-fp8-fast` (dự phòng) | 300 (Text Generation, theo tài liệu; chưa chạm) | — | — | 10.000 Neurons/ngày, chung mọi model. Đo: lượt chat ngắn ~8–13 Neurons, dịch JSON ~16–21 | 0h UTC (7h VN) | Chưa rõ |
| Unreal Speech | — | — | — | — | ký tự/tháng: | | Ghi nguồn? |

*Kết quả đo ở spike Task 42 (07/12/2026), thay cho các ô còn trống:*
- *Groq: giới hạn request/ngày (1.000) hồi dần theo thùng token, 86,4 giây mỗi request (header `x-ratelimit-reset-requests`), không phải cửa sổ 24 giờ cố định. RPM 30 xác nhận bằng `429` thật (`retry-after: 2`). TPM 8.000 xác nhận bằng `429`. **`qwen/qwen3.8-27b` có thêm hạn mức 1.000 token đầu ra/phút (OTPM)**, không có trong bảng ở console. Token/ngày (TPD) chưa chạm nên chưa thấy `429` của hạn mức ngày.*
- *Gemini: không có header hạn mức; thời gian chờ nằm trong thân lỗi (`retryDelay`). Số RPD và token chưa chạm nên để trống, xem trang rate limit trong AI Studio.*
- *Cloudflare: không có header hạn mức; response có `usage.neurons`. Chưa chạm 10.000 Neurons/ngày nên chưa thấy thân lỗi của hạn mức ngày.*

*Groq: số liệu chủ dự án đọc trong console ngày 07/12/2026. Thông báo của Groq dự kiến giảm còn 10 RPM / 100 RPD mỗi model từ 14/12/2026. Không dùng: `allam-2-7b` (model thiên về tiếng Ả Rập), `llama-prompt-guard-*` và `gpt-oss-safeguard-20b` (model phân loại an toàn, không dùng để chat), `orpheus-*` (TTS, chỉ 100 request và 3.600 token/ngày, không đủ thay Unreal Speech).*

## 4. Kiểm tra key (không lộ key)

Sau khi điền `.env`, dùng tập lệnh thử ở `docs/spikes/ai/` (xem README ở đó). Lệnh đọc key từ `.env`, chỉ in mã HTTP (200 = đúng, 401 = sai key, 429 = hết lượt), không in key.

## 5. Đổi chuỗi nhà cung cấp bằng biến môi trường (Task 45)

Không cần biến nào để chạy: chuỗi mặc định nằm trong `backend/src/main/resources/application.yml` (kiến trúc 8.6) và chỉ cần key của các nhà cung cấp có trong chuỗi của tính năng đang bật (`FEATURE_CHAT`, `FEATURE_TRANSLATION`). Muốn đổi thứ tự hoặc model mà không sửa code, đặt biến theo mẫu `VOCASMART_AI_CHAINS_<CHUOI>_<n>_<TRƯỜNG>` trên Render (hoặc trong `.env`):

| Phần | Giá trị |
|---|---|
| `<CHUOI>` | `CHAT`, `CHAT_OPENING` hoặc `TRANSLATION` |
| `<n>` | Thứ tự mục trong chuỗi, bắt đầu từ `0` |
| `<TRƯỜNG>` | `PROVIDER` (`groq`, `gemini`, `cloudflare`), `MODEL`, `REASONING_EFFORT` (`low`, `minimal`, `none`; bỏ biến này nếu model không suy luận) |

Ví dụ, chat chỉ dùng hai mục Groq:

```
VOCASMART_AI_CHAINS_CHAT_0_PROVIDER=groq
VOCASMART_AI_CHAINS_CHAT_0_MODEL=openai/gpt-oss-120b
VOCASMART_AI_CHAINS_CHAT_0_REASONING_EFFORT=low
VOCASMART_AI_CHAINS_CHAT_1_PROVIDER=groq
VOCASMART_AI_CHAINS_CHAT_1_MODEL=openai/gpt-oss-20b
VOCASMART_AI_CHAINS_CHAT_1_REASONING_EFFORT=low
```

Lưu ý:
- Biến của một chuỗi **thay thế toàn bộ chuỗi đó**: phải liệt kê đủ mọi mục muốn giữ. Chuỗi nào không có biến thì giữ nguyên mặc định.
- Model mới phải có đơn giá trong `pricing` của `application.yml` (gói free ghi 0); thiếu thì ứng dụng dừng khởi động và báo rõ mục nào thiếu.
- Không đặt key vào các biến này. Key chỉ ở `AI_GROQ_API_KEY`, `AI_GEMINI_API_KEY`, `AI_CLOUDFLARE_ACCOUNT_ID`, `AI_CLOUDFLARE_API_TOKEN`.

## 6. Đặt biến trên Render khi phát hành v1.1 (Task 52)

Chỉ làm khi đã có đủ key và đã lấy hạn mức thật (mục 3). Không dán key hay Account ID vào chat, commit hay log; chỉ nhập trực tiếp vào Render.

1. Render Dashboard → service backend → **Environment** → thêm bốn biến, cùng tên như trong `.env`: `AI_GROQ_API_KEY`, `AI_GEMINI_API_KEY`, `AI_CLOUDFLARE_API_TOKEN`, `AI_CLOUDFLARE_ACCOUNT_ID`. Không đặt `AI_NVIDIA_API_KEY` và `UNREAL_SPEECH_API_KEY`.
2. Lưu và để service tự triển khai lại; xem log khởi động: backend phải lên bình thường. Thiếu key hoặc Account ID của nhà cung cấp có trong chuỗi của tính năng đang bật thì backend dừng với thông báo nêu nhà cung cấp thiếu `api-key` (hoặc Account ID), không in giá trị.
3. Chỉ sau khi bước 2 ổn mới thêm `FEATURE_TRANSLATION=true` và `FEATURE_CHAT=true`, rồi triển khai lại. Tắt tính năng thì xóa biến hoặc đặt `false`; từ vựng, kiểm tra và ngữ pháp không phụ thuộc AI nên vẫn chạy.
4. Kiểm tra theo checklist ở `docs/PLAN.md`, Task 52.
