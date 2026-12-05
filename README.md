# Voca Smart

Ứng dụng web học từ vựng tiếng Anh cho nhóm nhỏ: danh mục từ riêng, ôn tập theo hộp Leitner, flashcard, ngữ pháp; v1.1 thêm Dịch, Chat AI, Shadowing.

- Yêu cầu: [docs/PRD.md](docs/PRD.md)
- Kiến trúc: [docs/TECH_ARCHITECTURE.md](docs/TECH_ARCHITECTURE.md)
- Design system: [docs/DESIGN.md](docs/DESIGN.md)
- Kế hoạch: [docs/PLAN.md](docs/PLAN.md)

## Công cụ cần có

| Công cụ | Phiên bản | Dùng cho |
|---|---|---|
| JDK | 21 (Temurin) | Backend. `JAVA_HOME` phải trỏ JDK 21 |
| Maven | Không cần cài | Dùng `./mvnw` trong `backend/` |
| Docker Desktop (WSL 2) | Bản mới | PostgreSQL local và Testcontainers |
| Node.js + npm | 24 / 11 | Frontend |
| GitHub CLI (`gh`) | Bản mới | PR, xem CI (không bắt buộc) |
| `psql`, `pg_dump` | Cùng hoặc mới hơn major version của Supabase | Xem DB, sao lưu và khôi phục |

### Cài trên Windows

```powershell
winget install -e --id EclipseAdoptium.Temurin.21.JDK
winget install -e --id Docker.DockerDesktop
winget install -e --id GitHub.cli
```

WSL 2 cần cài bằng PowerShell **chạy với quyền admin**:

```powershell
wsl --update --web-download
wsl --shutdown
wsl --version      # phải in ra "WSL version: ..."
```

Sau đó mở Docker Desktop, đợi báo "Engine running", rồi đăng nhập GitHub:

```powershell
gh auth login --hostname github.com --git-protocol https --web
```

Kiểm tra:

```powershell
java -version                 # 21
docker run --rm hello-world   # "Hello from Docker!"
docker compose version
gh auth status
```

### Lưu ý về PostgreSQL cài sẵn trên máy

Nếu máy đã có PostgreSQL chạy dưới dạng dịch vụ Windows (cổng 5432), container Postgres của dự án map ra cổng **5433** để không bị trùng. Dev và test luôn dùng Postgres trong Docker, cùng major version với Supabase (kiến trúc mục 13.4).

## Chạy local

> Các thư mục `backend/`, `frontend/`, `database/` được tạo từ Task 1 trong [docs/PLAN.md](docs/PLAN.md).

```bash
docker compose up -d postgres
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev     # http://localhost:8080
cd frontend && npm install && npm run dev                              # proxy /api -> localhost:8080
```

## Test

```bash
cd backend && ./mvnw verify                          # toàn bộ test BE, gồm Testcontainers (cần Docker)
cd backend && ./mvnw test -Dtest=AnswerGraderTest    # một lớp test
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
cd frontend && npx vitest run <đường dẫn file>        # một file test FE
```

E2E (Playwright + axe, `frontend/e2e/`): cần backend đang chạy. Playwright tự bật Vite ở cổng `E2E_PORT` (mặc định 5176) và proxy `/api` tới `E2E_API_URL` (mặc định `http://localhost:8080`).

```bash
cd frontend && npx playwright install chromium        # lần đầu
cd frontend && npx playwright test                    # backend dev ở 8080
cd frontend && E2E_API_URL=http://localhost:8083 npx playwright test e2e/grammar.spec.ts   # backend ở cổng khác, một file
```

## Triển khai

Kiến trúc mục 3.2 và 13: trình duyệt chỉ gọi tên miền Vercel; Vercel rewrite `/api/*` sang Render; Render kết nối Supabase qua session pooler. Chọn cùng khu vực **Singapore** cho Supabase và Render để giảm độ trễ.

Render và Vercel deploy từ nhánh `main` (mục 13.6); mỗi lần merge vào `main` là tự deploy.

### 1. Supabase (chỉ dùng PostgreSQL)

1. **New project** → khu vực *Southeast Asia (Singapore)* → đặt mật khẩu database mạnh và lưu vào trình quản lý mật khẩu.
2. Ghi lại **major version PostgreSQL** (*Project Settings → Infrastructure*). Local (`docker-compose.yml`) và Testcontainers (`TestcontainersConfiguration.POSTGRES_IMAGE`) phải dùng đúng major version này.
3. Nút **Connect** → **Session pooler** (không chọn *Direct connection* vì Render không có IPv6, không chọn *Transaction pooler* cổng 6543). Đổi chuỗi kết nối sang dạng JDBC:
   - `DB_URL=jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DB_USERNAME=postgres.<project-ref>`
   - `DB_PASSWORD=<mật khẩu database>`

### 2. Render (backend)

1. **New → Web Service** → chọn repo GitHub → **Language: Docker**, khu vực *Singapore*, gói *Free*.
2. **Branch:** `main`. **Root Directory:** để trống. **Dockerfile Path:** `backend/Dockerfile`. **Docker Build Context Directory:** `.` (gốc repo, vì Maven cần `database/migrations`).
3. **Health Check Path:** `/actuator/health`.
4. **Environment** (mục 13.7):

   | Biến | Giá trị |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Từ bước Supabase |
   | `SESSION_COOKIE_SECURE` | `true` |
   | `REGISTRATION_INVITE_CODE` | Mã mời; để trống thì ai cũng đăng ký được |
   | `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1` |
   | `FEATURE_TRANSLATION`, `FEATURE_CHAT`, `FEATURE_SHADOWING` | `false` |

5. URL dịch vụ có dạng `https://<tên-service>.onrender.com`. Ghi URL này vào `destination` trong `frontend/vercel.json`.

### 3. Vercel (frontend)

1. **Add New → Project** → chọn repo → **Root Directory:** `frontend` (Vercel tự nhận Vite: build `npm run build`, output `dist`).
2. *Settings → Environments → Production → Branch Tracking*: `main`.
3. Không cần biến môi trường: FE chỉ gọi `/api/...` cùng origin.

### Kiểm tra sau khi deploy

- `curl -i https://<vercel-domain>/api/v1/auth/csrf` có `Cache-Control: no-store` và `Set-Cookie: XSRF-TOKEN=...` **không có** `Domain`.
- Trên Chrome và Safari (thiết bị Apple thật): đăng ký, tải lại trang vẫn còn đăng nhập, đăng xuất rồi đăng nhập lại.
- Lần đầu sau 15 phút không dùng, Render Free phải khởi động lại (đo được khoảng 2 phút, xem kiến trúc mục 13.3).
