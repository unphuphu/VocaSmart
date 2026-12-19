# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Trạng thái repo

**Voca Smart** là ứng dụng học từ vựng tiếng Anh (giao diện tiếng Việt, desktop-only ≥ 1280px). Đang ở giai đoạn đầu: `backend/` có khung, schema V1 và xác thực (Task 1–3); `frontend/` có khung Vite/React, design token từ Stitch và API client (Task 4), màn Đăng nhập/Đăng ký (Task 5); đã deploy thử (Task 6): Vercel `https://vocasmart-gamma.vercel.app` rewrite sang Render `https://vocasmart.onrender.com`, database Supabase PostgreSQL 17. Xem tiến độ ở `docs/PLAN.md`.

Trên máy dev Windows, chạy `mvnw` từ Git Bash cần `JAVA_HOME` trỏ JDK 21 (Temurin) và Docker Desktop đang chạy (Testcontainers cần Docker). Integration test đặt tên `*IT` và chạy bằng failsafe ở pha `verify`, không chạy ở `./mvnw test`. Request thay đổi dữ liệu trong IT gửi CSRF bằng `RealCsrf.realCsrf(mockMvc)`; không dùng `SecurityMockMvcRequestPostProcessors.csrf()` vì nó thay `CsrfTokenRepository` dùng chung và làm hỏng các test chạy sau trong cùng context.

## Tài liệu là nguồn sự thật

Đọc `docs/` trước khi làm bất cứ việc gì (theo `.agents/rules/agent-rules.md`). Khi mâu thuẫn, ưu tiên: `TECH_ARCHITECTURE.md` → `PRD.md` → `PLAN.md`.

- `docs/TECH_ARCHITECTURE.md`: kiến trúc, DB, API, bảo mật, logic nghiệp vụ. Mỗi quyết định có mã `Qn` trỏ về nhật ký ở mục 18.
- `docs/PRD.md`: yêu cầu và quy tắc nghiệp vụ. `docs/DESIGN.md`: design system rút từ Stitch.
- `docs/API_DESCRIPTION.md`: mô tả từng API (mục đích, màn hình gọi, input/output, mã lỗi). Thêm hoặc sửa API backend thì cập nhật file này trong cùng PR.
- `.stitch/designs/*.html`: 19 màn hình tham chiếu, không build. Khi Stitch khác PRD thì theo PRD (kiến trúc mục 9.8).
- `docs/PLAN.md` là kế hoạch task (thay cho `tasks/plan.md` / `tasks/todo.md` mà skill `planning-and-task-breakdown` mặc định). Sau mỗi task phải cập nhật và đánh dấu hoàn thành. Task chỉ hoàn thành khi test tương ứng chạy xanh.
- Không tự ý đổi kiến trúc, thêm thư viện ngoài bảng ở mục 1.3, hay refactor code không liên quan. Muốn đổi thì cập nhật `TECH_ARCHITECTURE.md` trước.

## Lệnh (theo kiến trúc, mục 13)

```bash
docker compose up -d postgres                # Postgres local ở cổng 5433 (5432 đã bị dịch vụ PostgreSQL 18 của Windows chiếm), cùng major version với Supabase
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
cd backend && ./mvnw verify                  # toàn bộ test BE (gồm Testcontainers)
cd backend && ./mvnw test -Dtest=AnswerGraderTest            # một lớp unit test
cd backend && ./mvnw test -Dtest=AnswerGraderTest#methodName # một method
cd backend && ./mvnw verify -Dit.test=ApplicationSmokeIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false  # một integration test
cd frontend && npm install && npm run dev    # proxy /api -> localhost:8080
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
cd frontend && npx vitest run path/to/file.test.ts           # một file test FE
```

CI (`ci.yml`) chạy: `./mvnw verify`, rồi FE `lint`/`typecheck`/`test`/`test:scripts`/`build`, rồi Playwright (~5 kịch bản + axe).

## Kiến trúc tổng quan

Monorepo: Spring Boot (Java 21, Spring Boot 4.1, Maven) + React 19/Vite/TypeScript + PostgreSQL (Supabase). Phân kỳ: **v1.0** là lõi (tài khoản, từ vựng, kiểm tra/flashcard, tổng quan, streak, ngữ pháp, tìm kiếm); **v1.1** là Chat AI, Dịch, Shadowing, được bật/tắt bằng `vocasmart.features.*` (endpoint tắt trả 404).

Những điều cần đọc nhiều file mới thấy:

- **Một origin duy nhất.** FE chỉ gọi `/api/...` trên tên miền Vercel; `vercel.json` rewrite sang Render. Lý do: Safari chặn cookie bên thứ ba giữa `*.vercel.app` và `*.onrender.com`. Phải tắt cache rewrite (`x-vercel-enable-rewrite-caching: 0`), backend trả `Cache-Control: no-store`, và cookie `SESSION` không đặt `Domain`. Task đầu tiên của PLAN là spike kiểm chứng việc này.
- **Cách ly dữ liệu người dùng.** Luồng bắt buộc là `Controller → Service → Repository`. Repository dữ liệu người dùng kế thừa `UserOwnedRepository<T>` (không phải `JpaRepository`, mọi method có `userId`) nên quên lọc `userId` sẽ không biên dịch được. `userId` chỉ lấy từ `@CurrentUser`, không bao giờ từ client. Tài nguyên của người khác trả 404, và có integration test A/B trên mọi endpoint.
- **Logic nghiệp vụ là hàm thuần** trong `com.vocasmart.domain` (`AnswerGrader`, `LeitnerScheduler`, `StreakCalculator`, parser ngữ pháp). Chỉ dùng JDK, thời gian truyền qua tham số, có unit test. Trong service và domain không gọi `Instant.now()` hay `LocalDate.now()` không tham số; dùng bean `Clock` và `UserTimeService`.
- **"Hôm nay" theo múi giờ người dùng** (`app_user.timezone`, mặc định `Asia/Ho_Chi_Minh`). Server chạy UTC, DB lưu `timestamptz`.
- **Backend là nguồn sự thật.** Chấm bài, lịch ôn, streak, hạn mức đều tính ở BE. Mọi số trên UI tính từ dữ liệu thật, không dùng số mẫu của Stitch.
- **Schema.** Nguồn là `database/migrations/` (Flyway); Maven copy vào classpath `db/migration`. Không sửa migration đã merge, tạo `V{n+1}` mới. `ddl-auto=validate`. Bảng Spring Session tạo bằng Flyway. Hàm `unaccent` gọi qua `extensions.unaccent`, và index dùng `public.immutable_unaccent`.
- **Supabase chỉ làm PostgreSQL.** Kết nối qua session pooler cổng 5432 (Render không có IPv6, transaction pooler 6543 không hợp với JDBC). Pool tối đa 5.
- **AI (v1.1)** đi qua `AiGateway`/Spring AI. Chỉ dùng gói free không cần thẻ, nhiều nhà cung cấp xếp thành chuỗi và tự chuyển khi hết lượt hoặc lỗi (kiến trúc 8.6, Q49); chat chỉ gửi 6 tin gần nhất (Q52). Từ vựng và kiểm tra phải chạy được khi AI lỗi. Không gửi `username`, `displayName`, `userId` tới AI. Có hạn mức theo người và trần chi phí hằng ngày.
- **Frontend.** Component không gọi `fetch` trực tiếp; mọi lời gọi API đi qua `features/<feature>/api.ts` + `hooks.ts` (TanStack Query) + `lib/api/client.ts` (xử lý CSRF, đọc lại cookie `XSRF-TOKEN` trước mỗi request, và ProblemDetail). Kiểu TS sinh từ OpenAPI. Tailwind v4 cấu hình bằng CSS `@theme` trong `src/styles/tokens.css`, không có `tailwind.config.ts`. Token màu theo ngữ nghĩa: khi chuyển HTML Stitch, bỏ tiền tố `light-`/`dark-` (`bg-light-primary` ⇒ `bg-primary`); chế độ tối bằng class `.dark`. Kiểu API sinh bằng `npm run gen:api` (cần backend `dev` chạy) vào `src/lib/api/schema.d.ts`. Không dùng thư viện i18n, chữ gom vào `messages.ts`. Nội dung người dùng và AI chỉ hiển thị dạng văn bản thuần, không dùng `dangerouslySetInnerHTML`, không render Markdown/HTML từ AI.

## Nội dung học (bài học theo buổi)

- `docs/learning/LEARNED_CONTENT.md` ghi lại mọi buổi đã nhập vào app (chủ đề, từ, ngữ pháp, trạng thái) và `docs/learning/learned-terms.txt` là danh sách từ đã học. **Mỗi lần nhập buổi học mới vào app, cập nhật cả hai file** (chủ dự án yêu cầu, 19/12/2026).
- Bài soạn sẵn chưa nhập ở `database/content/lessons/`; soạn buổi mới thì tránh từ trong `learned-terms.txt` và các điểm ngữ pháp đã học. `LessonContentFilesTest` kiểm từng file qua `ImportValidator`.

## Quy tắc bắt buộc

- Giao diện tiếng Việt, viết hoa kiểu câu, đúng design system. Mọi màn hình có trạng thái trống, đang tải, lỗi và dùng được bằng bàn phím (WCAG 2.2 AA).
- Không đưa bí mật hoặc khóa API vào mã nguồn. Không log mật khẩu, nội dung chat/dịch, tên đăng nhập ở mức INFO.
- Không tắt hoặc bỏ qua test để CI xanh.

## Skills trên Windows

`.claude/skills/*` trong repo là symlink sang `.agents/skills/*`. Nếu `core.symlinks=false`, Git tạo file text thay vì symlink và skill không nạp được. Cách sửa: tạo directory junction (`New-Item -ItemType Junction`) hoặc bật Developer Mode rồi `git config core.symlinks true`.
