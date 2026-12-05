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
