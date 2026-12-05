# database

Nguồn sự thật của schema PostgreSQL. Thiết kế chi tiết và ERD: [docs/TECH_ARCHITECTURE.md](../docs/TECH_ARCHITECTURE.md) mục 4.

## Cách chạy

Flyway chạy migration khi backend khởi động. Maven copy `migrations/*.sql` vào classpath `db/migration` (xem `backend/pom.xml`).

```bash
docker compose up -d postgres                                        # Postgres local, cổng 5433
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # chạy migration rồi khởi động
psql -h localhost -p 5433 -U vocasmart vocasmart                     # mật khẩu dev: vocasmart
```

## Migration

| File | Nội dung |
|---|---|
| `V1__init_schema.sql` | Extension `unaccent`, `pg_trgm` (schema `extensions`), hàm `public.immutable_unaccent`, bảng Spring Session, mọi bảng v1.0 |
| `V2__seed_grammar_tenses.sql` | 12 thì hệ thống (Task 22) |
| `V3+` | Bảng và dữ liệu v1.1, số lấy tiếp khi tới lượt (Task 38, 44) |

## Quy ước

- Không sửa migration đã merge. Muốn đổi thì tạo `V{n+1}__mo_ta.sql`.
- `snake_case`, tên bảng số ít, khóa chính `uuid` (`gen_random_uuid()`), thời điểm `timestamptz` (UTC), ngày theo người dùng `date`.
- Enum lưu `varchar` + `CHECK (... IN (...))`, không dùng kiểu `ENUM` của PostgreSQL.
- Bảng dữ liệu người dùng có `user_id ... REFERENCES app_user(id) ON DELETE CASCADE`.
- `word` tham chiếu `category` bằng khóa kép `(category_id, user_id)`, nên từ không thể nằm trong danh mục của người khác.
- Gọi extension bằng tên đầy đủ: `extensions.unaccent(...)`, `extensions.gin_trgm_ops`. Index tìm kiếm dùng `public.immutable_unaccent(lower(...))`.
- `seed/dev_sample_data.sql` (khi có) chỉ dùng cho dev, không bao giờ chạy trên Supabase.

## Sao lưu và khôi phục (kiến trúc mục 13.5)

`.github/workflows/backup.yml` chạy `pg_dump --format=custom` (client PostgreSQL 17) mỗi 02:00 sáng Chủ nhật giờ Việt Nam và khi chạy tay. Bản dump chỉ gồm schema `public` (bảng ứng dụng và `flyway_schema_history`), lưu thành artifact riêng tư của repo trong 90 ngày, tên `vocasmart-<thời điểm UTC>.dump`.

### Đặt secret `SUPABASE_DB_URL` (một lần)

1. Supabase dashboard → **Connect** → **Session pooler** (IPv4, cổng 5432), chép chuỗi dạng URI:
   `postgresql://postgres.<project-ref>:<mật khẩu>@aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require`
   Mật khẩu có ký tự đặc biệt thì mã hóa URL (ví dụ `@` → `%40`). Không dùng transaction pooler (cổng 6543).
2. GitHub repo → **Settings → Secrets and variables → Actions → New repository secret**, tên `SUPABASE_DB_URL`, dán chuỗi trên. Hoặc: `gh secret set SUPABASE_DB_URL` rồi dán khi được hỏi (không gõ chuỗi vào dòng lệnh để khỏi lưu trong lịch sử shell).
3. Chạy thử: tab **Actions → Backup → Run workflow** (hoặc `gh workflow run backup.yml`), chờ xanh và thấy artifact ở trang của lần chạy. Thiếu secret thì job dừng ngay với lỗi "Thiếu secret".

### Khôi phục

Cần client PostgreSQL 17 (`pg_restore`). Trên Windows có thể dùng Docker: `docker run --rm -it -v "$PWD:/work" -w /work postgres:17 bash`.

```bash
gh run download <run-id> --dir backup           # hoặc tải artifact từ trang Actions
DUMP=backup/vocasmart-<thời điểm>.dump/vocasmart-<thời điểm>.dump
TARGET='postgresql://postgres.<ref-mới>:<mật khẩu>@aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require'

# 1. Extension nằm ngoài schema public nên không có trong bản dump; tạo trước (Supabase mới đã có schema "extensions").
psql "$TARGET" -v ON_ERROR_STOP=1 -c "create schema if not exists extensions;
  create extension if not exists unaccent with schema extensions;
  create extension if not exists pg_trgm with schema extensions;"

# 2. Bỏ lệnh CREATE SCHEMA public (database đích đã có schema public) rồi khôi phục trong một transaction.
pg_restore --list "$DUMP" | grep -v -E 'SCHEMA - public|COMMENT - SCHEMA public' > restore.list
pg_restore --dbname="$TARGET" --no-owner --no-privileges --single-transaction --exit-on-error -L restore.list "$DUMP"

# 3. Kiểm tra số dòng từng bảng so với nguồn (nếu nguồn còn truy cập được).
psql "$TARGET" -c "select (select count(*) from app_user) as app_user, (select count(*) from category) as category,
  (select count(*) from word) as word, (select count(*) from review_session) as review_session,
  (select count(*) from study_day) as study_day, (select count(*) from grammar_topic) as grammar_topic;"
```

Database đích phải trống (project Supabase mới). Sau khi khôi phục, đổi `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` trên Render sang project mới; Flyway thấy `flyway_schema_history` đã đủ nên không chạy lại migration. Phiên đăng nhập (`spring_session`) cũng được khôi phục.
