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
