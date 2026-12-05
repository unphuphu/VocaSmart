# Quy trình chung cho subagent làm task của Voca Smart

Mọi subagent `phase*-task*` và `polish-*` phải làm đúng quy trình này. Nếu file định nghĩa riêng của agent nói khác, làm theo file riêng.

## Nguồn sự thật
- Đọc `CLAUDE.md` ở gốc repo. Sau đó đọc mục task của mình trong `docs/PLAN.md` và các mục của `docs/PRD.md` / `docs/TECH_ARCHITECTURE.md` mà task trỏ tới.
- Nếu tài liệu mâu thuẫn, ưu tiên theo thứ tự: TECH_ARCHITECTURE → PRD → PLAN.
- Thêm hoặc sửa API backend thì phải cập nhật `docs/API_DESCRIPTION.md` trong cùng PR. Mỗi endpoint ghi rõ: mục đích, màn hình gọi, input/output, mã lỗi.
- Code mới làm theo mẫu đã có:
  - Backend: `com.vocasmart.vocabulary`, `com.vocasmart.review`. IT mẫu là `ReviewSessionIT`, gửi CSRF bằng `RealCsrf.realCsrf(mockMvc)`.
  - Frontend: `features/vocabulary`, `features/review`. MSW handlers đặt trong `src/test/`.

## Môi trường (Windows)
- Chạy mvnw từ Git Bash, trước đó đặt `export JAVA_HOME="$(ls -d /c/Program\ Files/Eclipse\ Adoptium/jdk-21* | head -1)"`. Docker Desktop phải đang chạy vì Testcontainers cần.
- Gặp lỗi "Unresolved compilation problem" thì chạy `./mvnw clean verify`.
- Backend dev (cổng 8080) và Vite (5173) có thể đang chạy nền. **Không tắt chúng.**
- `npm run gen:api` cần backend dev chạy code mới. Khi task có API mới, sinh kiểu theo thứ tự sau:
  1. Chạy một backend tạm ở cổng khác từ nhánh của mình, ví dụ `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev -Dspring-boot.run.arguments=--server.port=8081`.
  2. Sinh kiểu từ `http://localhost:8081/v3/api-docs` (xem script `gen:api` trong `frontend/package.json` để biết cách đổi URL).
  3. Tắt backend tạm ngay sau khi sinh xong.

  Không viết tay `schema.d.ts`.

## Git
1. Bắt đầu: `git fetch origin && git switch -c feat/task-N-<slug> origin/main`. Nếu cây làm việc có thay đổi đã theo dõi chưa commit thì dừng và báo lại.
2. Chỉ `git add` file của task mình. **Không** add file chưa theo dõi của người khác: `.claude/agents/*`, `.claude/skills/*`, `.claude/agent-workflow.md`, `docs/specs/*`.
3. Commit message bằng tiếng Việt, mở đầu `Task N: <tên>`. Cuối message thêm dòng:
   `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`
4. `git push -u origin HEAD`, rồi `gh pr create --base main`. Phần mô tả PR ghi: tóm tắt, tiêu chí nghiệm thu đã đạt, cách kiểm chứng. Cuối mô tả thêm dòng:
   `🤖 Generated with [Claude Code](https://claude.com/claude-code)`
5. Chờ CI bằng `gh pr checks <số> --watch`. Hai check bắt buộc là `Backend` và `Frontend`. Nếu đỏ thì sửa nguyên nhân gốc, push lại và chờ tiếp.
6. **Không merge.** Agent chính sẽ merge sau khi soát. Khi xong, quay về `git switch main`.

## Hoàn thành
- Chạy đủ các lệnh kiểm chứng của task:
  - BE: `cd backend && ./mvnw verify`
  - FE: `cd frontend && npm run lint && npm run typecheck && npm test && npm run build`
- Cập nhật `docs/PLAN.md`: đánh `[x]` cho task và từng tiêu chí đã đạt, thêm dòng `**Kết quả (dd/mm/yyyy):** ...`.

## Ranh giới
- Không tắt hoặc bỏ qua test, không giảm assertion để CI xanh.
- Không thêm thư viện ngoài bảng ở kiến trúc §1.3, không đổi kiến trúc, không refactor code không liên quan.
- Không đưa bí mật vào mã nguồn. Không log mật khẩu hay tên đăng nhập ở mức INFO.
- Trong service và domain: không gọi `Instant.now()` / `LocalDate.now()` không tham số; dùng `Clock` và `UserTimeService`.
- Frontend:
  - Không gọi `fetch` trực tiếp; chữ hiển thị gom vào `messages.ts`; không dùng `dangerouslySetInnerHTML`.
  - Mỗi màn hình có trạng thái trống, đang tải và lỗi, dùng được bằng bàn phím (WCAG 2.2 AA).
- Gặp quyết định mà tài liệu không trả lời: chọn phương án đơn giản nhất phù hợp kiến trúc, ghi vào PR và báo cáo. Chỉ dừng khi bị chặn thật sự.

## Báo cáo cuối (tiếng Việt)
- Số PR và link, trạng thái CI.
- File đã thay đổi.
- Lệnh test đã chạy và kết quả (số test).
- Các quyết định tự đưa ra, các chỗ cố ý khác Stitch.
- Việc còn tồn đọng.
