# Voca Smart - Product Requirement Document (PRD)

## 1. Giới thiệu dự án (Project Overview)
**Voca Smart** là ứng dụng web học tiếng Anh dành cho nhiều người dùng, giúp người học xây dựng kho từ vựng riêng, ôn tập đúng lúc và luyện thêm ngữ pháp, dịch, hội thoại với AI và shadowing trong cùng một nơi.

Mỗi người học có một **tài khoản riêng**, tạo các **danh mục từ vựng** theo chủ đề (Giao tiếp công sở, IELTS Writing, Công nghệ & IT...), thêm từ mới và được nhắc ôn qua **Flashcard** hoặc các bài **kiểm tra gõ nghĩa**. Giao diện trẻ trung, tối giản, tông xanh ngọc lục bảo, font chữ lấy cảm hứng từ Stitch (Outfit, Inter, JetBrains Mono).

---

## 2. Đối tượng mục tiêu (Target Audience)
- **Sinh viên:** Cần mở rộng vốn từ cho học tập, thi IELTS, đọc tài liệu tiếng Anh.
- **Người đi làm:** Cần tiếng Anh giao tiếp công sở, họp, phỏng vấn, viết email.
- **Người tự học:** Muốn một công cụ nhẹ, không áp lực, giúp duy trì thói quen học mỗi ngày (streak, mục tiêu 25 từ/ngày).

Ở v1, ứng dụng dành cho **một nhóm nhỏ (dưới 50 người)**, đăng ký bằng mã mời. Đây là dự án cá nhân, phi thương mại.

---

## 2a. Phân kỳ phát hành

| Mốc | Tính năng |
|---|---|
| **v1.0 (lõi)** | Tài khoản (4.1), Tổng quan (4.2), Danh mục & từ vựng (4.3), Kiểm tra & Flashcard (4.4), Ngữ pháp (4.5), Tìm kiếm (4.9), Mục tiêu ngày, Streak & Cài đặt (4.10), chế độ sáng/tối |
| **v1.1** | Chat AI (4.6), Dịch tiếng Anh (4.7), Shadowing (4.8) |

Trong v1.0, ba mục *Dịch tiếng Anh*, *Shadowing*, *Chat AI* vẫn có trên thanh điều hướng và trên Tổng quan để bố cục khớp thiết kế, nhưng hiện nhãn **"Sắp ra mắt"** và không bấm được.

---

## 3. Trải nghiệm người dùng & Vòng lặp học tập cốt lõi (Core Loop)

### 3.1. Vòng lặp học tập chính (Core Loop)
```mermaid
graph TD
    A[Đăng nhập / Đăng ký] --> B[Trang tổng quan: N từ cần ôn hôm nay]
    B --> C[Thêm từ mới vào danh mục]
    B --> D[Chọn chế độ ôn tập]
    C --> D
    D --> E{Chế độ?}
    E -- Flashcard --> F[Lật thẻ & tự chấm 3 mức]
    E -- Theo ngày / tuần / ngẫu nhiên / danh mục --> G[Gõ nghĩa tiếng Việt & Kiểm tra]
    F --> H[Cập nhật hộp ôn tập của từ]
    G --> H
    H --> I{Còn từ trong phiên?}
    I -- Còn --> E
    I -- Hết --> J[Tổng hợp kết quả]
    J --> K{Có từ sai?}
    K -- Có --> L[Ôn lại các từ sai]
    L --> E
    K -- Không --> B
```

### 3.2. Luồng người dùng chính
1. **Lần đầu:** Đăng ký → Tổng quan trống ("Bạn chưa có từ nào, hãy tạo danh mục đầu tiên") → Tạo danh mục → Thêm từ → Quay lại Tổng quan thấy "10 từ cần ôn", vì từ mới đến hạn ôn ngay trong ngày.
2. **Hằng ngày:** Đăng nhập → "18 từ cần ôn" → Flashcard hoặc gõ nghĩa → Tổng hợp → Ôn lại từ sai → Streak tăng.
3. **Gặp từ lạ:** Dịch một câu → Lưu từ nổi bật vào danh mục → Từ xuất hiện trong lịch ôn.
4. **Luyện nói:** Chat AI theo chủ đề hoặc luyện một bài Shadowing → Xem điểm.

### 3.3. Điều hướng (Desktop-only)
Thanh điều hướng bên trái gồm 7 mục theo thứ tự: **Tổng quan**, **Danh mục từ mới**, **Kiểm tra & Flashcard**, **Ngữ pháp tiếng Anh**, **Dịch tiếng Anh**, **Shadowing**, **Chat AI**. Thanh trên cùng có ô tìm kiếm, streak "N ngày" và nút **Thêm từ mới**. Cuối thanh bên trái là avatar, tên người dùng và mục tiêu ngày.

---

## 4. Các tính năng chính (Key Features)

### 4.1. Tài khoản người dùng (Authentication)
*   **Đăng ký:** Nhập *Họ và tên*, *Tên đăng nhập*, *Mật khẩu* và *Mã mời* (khi hệ thống bật mã mời). Có nút hiện/ẩn mật khẩu. Thiếu trường nào thì báo lỗi bằng chữ rõ ràng. Đăng ký xong vào thẳng Tổng quan.
*   **Đăng nhập:** Bằng *Tên đăng nhập* và *Mật khẩu*. Sai thì báo chung "Tên đăng nhập hoặc mật khẩu không đúng", không tiết lộ sai trường nào.
*   **Nhiều người dùng:** Dữ liệu của mỗi người hoàn toàn riêng biệt. Người này không bao giờ thấy từ vựng, hội thoại hay kết quả của người khác.
*   **Quy tắc bổ sung:**
    *   Tên đăng nhập duy nhất, không phân biệt hoa thường, dài 3–30 ký tự, chỉ gồm chữ thường không dấu, số, dấu chấm và gạch dưới (`a-z 0-9 . _`).
    *   Họ và tên 1–60 ký tự. Mật khẩu 8–128 ký tự.
    *   Sai mật khẩu 5 lần trong 15 phút thì tạm khóa đăng nhập tên đó 15 phút.
    *   **Mã mời:** Quản trị viên đặt một mã mời chung. Sai mã thì báo "Mã mời không đúng". Khi không đặt mã thì ai cũng đăng ký được.
    *   Chưa có "Quên mật khẩu" ở v1.

### 4.2. Trang tổng quan học tập (Dashboard)
*   **Lời chào:** "Chào {tên}, hôm nay có {N} từ cần ôn" kèm ngày hiện tại.
*   **Tiến độ ngày:** "{đã ôn} / {mục tiêu} từ hôm nay", mục tiêu mặc định 25 từ.
*   **Thẻ Hôm nay học gì (Q63):** ba việc trong ngày kèm dấu đã xong: *Ôn từ đến hạn* (số từ đến hạn và đã ôn so với mục tiêu; nút *Ôn 50 từ lâu nhất* mở Flashcard, mỗi lượt lấy 50 từ đến hạn lâu nhất để giảm dần tồn đọng), *Học Buổi N* (buổi nhỏ nhất *Đang học*, không có thì buổi nhỏ nhất *Chưa học*) và *Luyện tập Buổi N* (xong khi đã làm xong một bộ hôm nay, có điểm cao nhất). Nút *Học tiếp Buổi N* mở buổi đó. Học hết các buổi đã nhập thì mời nhập buổi tiếp theo.
*   **Khối Kiểm tra từ mới:** Chip chế độ (Flashcard, Theo ngày, Theo tuần, Ngẫu nhiên, Theo danh mục), thẻ flashcard mẫu, nút *Bắt đầu ôn Flashcard* và *Làm bài kiểm tra* (mở chế độ gõ nghĩa *Theo ngày*; ứng dụng không có dạng trắc nghiệm nhiều lựa chọn).
*   **Khối Luyện tập kỹ năng:** 4 thẻ dẫn tới Ngữ pháp, Dịch, Shadowing, Chat AI, mỗi thẻ có một dòng trạng thái thật (ví dụ "Đang học: Hiện tại hoàn thành 8/12 thì"). Ở v1.0, thẻ Dịch, Shadowing, Chat AI hiện "Sắp ra mắt".
*   **Danh mục từ mới:** Danh sách danh mục kèm số từ cần ôn và tổng số từ, link *Quản lý* và nút *Tạo danh mục mới*.
*   **Lịch học tập:** Lịch tháng đánh dấu ngày đã học, hiển thị "Ngày đã vào học X / Y ngày".
*   **Streak:** Số ngày học liên tiếp, hiển thị biểu tượng ngọn lửa ở thanh trên cùng.

### 4.3. Quản lý danh mục & từ vựng (Vocabulary)
*   **Danh mục:** Mỗi danh mục có *Tên* (bắt buộc) và *Mô tả ngắn* (tùy chọn). Khi tạo có thẻ xem trước theo thời gian thực. Tên không trùng trong cùng một người dùng. Sửa và xóa danh mục có hộp thoại xác nhận. **Xóa danh mục sẽ xóa luôn mọi từ bên trong**; hộp thoại ghi rõ "Danh mục này có N từ, xóa sẽ mất cả N từ".
*   **Danh sách danh mục:** Hiển thị số từ, số từ cần ôn hôm nay và phần trăm đã thuộc (số từ ở trạng thái *Đã thuộc* / tổng số từ). Bộ lọc **Tất cả**, **Cần ôn hôm nay**, **Đã thuộc**; số trên mỗi chip là **số danh mục** khớp bộ lọc. Danh mục thuộc nhóm *Cần ôn hôm nay* khi còn ít nhất 1 từ đến hạn; thuộc nhóm *Đã thuộc* khi có ít nhất 1 từ và mọi từ đều ở trạng thái *Đã thuộc*. Danh mục đã ôn xong hiện "Đã hoàn thành hôm nay". Nút **Ôn danh mục này** mở kiểm tra theo danh mục.
*   **Từ trong danh mục:** Mỗi dòng gồm nút loa phát âm, từ, từ loại kèm nghĩa, câu ví dụ, huy hiệu *Cần ôn* hoặc *Đã thuộc*, nút sửa. Phân trang 10 từ mỗi trang.
*   **Thêm từ mới:** Gồm *Danh mục*, *Từ tiếng Anh* (bắt buộc), *Từ loại* (tùy chọn: Động từ, Danh từ, Tính từ, Trạng từ, Cụm động từ, Cụm từ), *Nghĩa tiếng Việt* (bắt buộc), *Câu ví dụ* và *Nghĩa câu ví dụ* (tùy chọn). Không cho thêm từ đã có trong **cùng danh mục** (so không phân biệt hoa thường); báo "Từ này đã có trong danh mục". Hai danh mục khác nhau được chứa cùng một từ. Sửa từ hoặc nghĩa không làm thay đổi lịch ôn. Có thẻ xem trước từ, nút nghe phát âm và mục *Vừa thêm gần đây*. Có thể thêm nhanh bằng hộp thoại từ thanh trên cùng.
*   **Nhiều nghĩa chấp nhận:** Một từ có thể có nhiều nghĩa tiếng Việt (nhập cách nhau bằng dấu phẩy) để chấm bài gõ nghĩa công bằng hơn.

### 4.4. Kiểm tra từ mới & Flashcard (Review & Test)
Năm chế độ dùng chung một khung: chọn chế độ, chọn phạm vi, làm lần lượt từng từ, ra bảng tổng hợp.

| Chế độ | Phạm vi mặc định |
|---|---|
| **Flashcard** | Từ đến hạn ôn hôm nay; chọn được tất cả danh mục hoặc một danh mục |
| **Theo ngày** | Từ học hôm nay (thêm hoặc ôn trong ngày) hoặc từ đến hạn hôm nay |
| **Theo tuần** | Từ đã thêm hoặc làm sai trong 7 ngày qua |
| **Từ mới ngẫu nhiên** | 10 từ ngẫu nhiên trong toàn bộ kho |
| **Theo danh mục** | Mọi từ của danh mục đã chọn, thứ tự ngẫu nhiên |

Mỗi phiên tối đa 50 từ.

*   **Flashcard:** Mặt trước hiện từ, từ loại, danh mục và nút loa. Nhấn *Lật thẻ* để xem nghĩa và câu ví dụ. Người học tự chấm 3 mức: **Chưa nhớ**, **Cần ôn thêm**, **Đã thuộc**. Có tiến độ "k / N" và hàng đợi "Từ tiếp theo". Trong phần trăm đúng và nút *Ôn lại N từ sai*, chỉ **Đã thuộc** được tính là đúng; *Cần ôn thêm* và *Chưa nhớ* tính là chưa đúng.
*   **Gõ nghĩa:** Hiện từ tiếng Anh, người học gõ nghĩa tiếng Việt rồi bấm *Kiểm tra* (hoặc Enter). Nút *Kiểm tra* bị tắt khi ô nhập trống (sau khi cắt khoảng trắng), và Enter khi ô trống không gửi. Người học không nhớ nghĩa thì bấm *Không biết*: ứng dụng gửi câu trả lời rỗng và tính là sai. Nút *Gợi ý* hiện câu ví dụ; từ không có câu ví dụ thì nút bị tắt và ghi rõ "Từ này chưa có câu ví dụ".
*   **Phản hồi:** Đúng thì hiện "Chính xác", sai thì hiện "Sai rồi! Nghĩa của từ là: ...". Khóa ô nhập, tự chuyển từ sau **3 giây** có bộ đếm ngược, hoặc bấm *Từ tiếp theo* để qua ngay.
*   **Kết quả phiên học:** Phần trăm đúng và số lượng Đã thuộc / Cần ôn / Chưa nhớ cập nhật theo thời gian thực.
*   **Tổng hợp kết quả:** Bảng gồm Từ, Nghĩa của từ, Nghĩa đã điền, Trạng thái (Đúng/Sai), phần trăm đúng và lời động viên. Nút *Ôn lại N từ sai* và *Bắt đầu lượt mới*.
*   **Trạng thái trống:** Khi không có từ trong phạm vi, hiện hướng dẫn "Thêm từ mới" hoặc "Chọn phạm vi khác".

**Quy tắc chấm bài gõ nghĩa:** Chuẩn hóa cả đáp án và câu trả lời (chữ thường, bỏ dấu tiếng Việt, bỏ dấu câu, gộp khoảng trắng). Đúng khi câu trả lời bằng một nghĩa chấp nhận, hoặc chứa trọn nghĩa đó. Chiều ngược lại (đáp án chứa câu trả lời) chỉ đúng khi câu trả lời dài từ 3 ký tự và chiếm từ 60% độ dài đáp án. Câu trả lời rỗng (gửi qua nút *Không biết*) là sai. **Ngoại lệ phủ định:** câu trả lời chứa trọn đáp án nhưng phần thừa có từ phủ định (*không, chẳng, chưa, đừng*) thì là sai; ví dụ đáp án "khả thi", gõ "không khả thi" là sai.

**Lịch ôn tập (hộp Leitner):**

| Hộp | Khoảng cách ôn | Trạng thái hiển thị |
|---|---|---|
| 0 | Cùng ngày | Chưa nhớ (từ mới và từ vừa sai) |
| 1 | 1 ngày | Cần ôn |
| 2 | 3 ngày | Cần ôn |
| 3 | 7 ngày | Đã thuộc |
| 4 | 14 ngày | Đã thuộc |
| 5 | 30 ngày | Đã thuộc |

Từ **đến hạn hôm nay** khi `next_review_at` nằm trong hôm nay hoặc trước đó, theo múi giờ của người dùng.

| Kết quả | Từ đã đến hạn | Từ chưa đến hạn |
|---|---|---|
| Gõ nghĩa đúng / Flashcard "Đã thuộc" | Lên 1 hộp (tối đa hộp 5) | Giữ nguyên hộp và lịch ôn |
| Flashcard "Cần ôn thêm" | Giữ nguyên hộp, tối thiểu hộp 1 | Giữ nguyên hộp và lịch ôn |
| Gõ nghĩa sai / Flashcard "Chưa nhớ" | Về hộp 0 | Về hộp 0 |

Lý do: ôn một từ chưa đến hạn nhiều lần trong ngày (chế độ Ngẫu nhiên, Theo danh mục, Theo tuần) không được đẩy từ lên hộp cao khi người học chưa thật sự nhớ lâu. Trả lời sai thì luôn đưa từ về ôn lại.

### 4.5. Ngữ pháp tiếng Anh (Grammar)
Phần Ngữ pháp gồm 3 màn hình: **Danh sách**, **Chi tiết cấu trúc** và **Thêm cấu trúc**. Người học xem **12 thì tiếng Anh có sẵn** và tự xây dựng **bộ cấu trúc ngữ pháp cá nhân** của mình.

**Nguồn nội dung**
*   **12 thì tiếng Anh (hệ thống):** Do dự án soạn sẵn, đúng chuyên môn, có công thức, mô tả và ví dụ. Mỗi thì còn có **bài học chi tiết**: định nghĩa, cấu trúc khẳng định/phủ định/nghi vấn, quy tắc chia động từ, các cách dùng kèm ví dụ song ngữ, dấu hiệu nhận biết, phân biệt với thì dễ nhầm và lỗi thường gặp. Mọi người dùng đều thấy đủ 12 thì, chỉ xem, không sửa hay xóa được.
*   **Các cấu trúc ngữ pháp (cá nhân):** Hệ thống **không có sẵn** cấu trúc nào. Tất cả do người dùng tự thêm (ví dụ Câu điều kiện, Câu bị động, Mệnh đề quan hệ). Mỗi người chỉ thấy cấu trúc của chính mình, giống như từ vựng. Người dùng mới bắt đầu với danh sách trống.
*   **Trạng thái học** luôn riêng theo từng người dùng, áp dụng cho cả 12 thì và các cấu trúc cá nhân.

**Màn hình Danh sách**
*   **Hai tab:** *Các thì tiếng Anh (12)* và *Các cấu trúc ngữ pháp (N)*. Số ở tab thì luôn là 12. N là số cấu trúc người dùng đã thêm, tính từ dữ liệu thật, không viết cứng.
*   **Nút thêm:** *Thêm cấu trúc ngữ pháp* nằm cùng hàng với hai tab, mở màn hình Thêm.
*   **Thẻ ngữ pháp:** Tên tiếng Việt, tên tiếng Anh, công thức (font mono, màu chủ đạo), mô tả ngắn, ví dụ tiếng Anh kèm nghĩa tiếng Việt và huy hiệu trạng thái ở góc trên bên phải.
*   **Mở chi tiết:** Bấm vào thẻ (hoặc Enter/Space khi đang focus) mở màn hình Chi tiết của đúng thẻ đó.
*   **Tìm kiếm:** Ô tìm kiếm ở thanh trên cùng lọc các thẻ trong tab đang mở theo tên, công thức và mô tả.
*   **Trạng thái trống:** Tab *Các cấu trúc ngữ pháp* của người dùng mới hiện "Bạn chưa có cấu trúc ngữ pháp nào" kèm nút *Thêm cấu trúc ngữ pháp*. Tìm không thấy kết quả cũng hiện thông báo tương ứng.

**Màn hình Chi tiết cấu trúc**
*   **Điều hướng:** Nút quay lại (mũi tên) và liên kết *Quay lại danh sách* về màn hình Danh sách.
*   **Thông tin hiển thị:** *Phân loại* (Các thì tiếng Anh hoặc Các cấu trúc ngữ pháp), *Trạng thái* (huy hiệu), *Tiêu đề* dạng "Tên tiếng Việt (Tên tiếng Anh)", *Công thức* (font mono), *Mô tả* và *Ví dụ* (câu tiếng Anh, xuống dòng là nghĩa tiếng Việt trong ngoặc đơn). Với 12 thì, bên dưới có thêm *Bài học chi tiết* hiển thị đầy đủ, kèm mục lục để nhảy tới từng phần.
*   **Cập nhật trạng thái:** Ba nút *Chưa học*, *Đang ôn*, *Đã học*, nút đang chọn có nền chủ đạo và dấu tích. Chọn xong lưu ngay vào tài khoản và huy hiệu trạng thái đổi theo. Quay lại danh sách thì huy hiệu ở thẻ cũng đã đổi.
*   **Dữ liệu theo thẻ:** Mọi trường hiển thị đều lấy từ chính thẻ được mở (theo mã định danh), không truyền qua địa chỉ trang.
*   **Sửa và xóa:** Cấu trúc cá nhân có nút *Sửa* và *Xóa* (xóa có hộp thoại xác nhận). 12 thì hệ thống không có hai nút này.

**Màn hình Thêm cấu trúc ngữ pháp**
*   **Bố cục:** Biểu mẫu bên trái, thẻ *Xem trước thẻ ngữ pháp* bên phải cập nhật theo thời gian thực khi gõ. Nút quay lại và nút *Hủy* về màn hình Danh sách.
*   **Chỉ thêm cấu trúc:** Mọi thẻ thêm ở màn hình này đều thuộc tab *Các cấu trúc ngữ pháp*, vì 12 thì là nội dung cố định của hệ thống. Vì vậy ô *Phân loại* trong thiết kế Stitch (có hai lựa chọn) được bỏ khỏi biểu mẫu.
*   **Các trường:**
    *   *Tiêu đề* (bắt buộc): một ô nhập theo mẫu "Tên tiếng Việt (Tên tiếng Anh)", ví dụ "Câu điều kiện loại 2 (Second Conditional)". Hệ thống tách phần trong ngoặc cuối làm tên tiếng Anh để hiển thị trên thẻ. Nếu không có ngoặc thì chỉ hiện tên tiếng Việt.
    *   *Công thức* (bắt buộc): font mono, ví dụ "If + S + V2/ed, S + would/could + V-inf".
    *   *Mô tả* (bắt buộc): cách dùng, ngữ cảnh giao tiếp hoặc lưu ý ngữ pháp.
    *   *Ví dụ* (bắt buộc): câu tiếng Anh, xuống dòng rồi nghĩa tiếng Việt trong ngoặc đơn.
    *   *Trạng thái học*: ba lựa chọn *Chưa học* (mặc định), *Đang ôn*, *Đã học*.
    *   *Bài học chi tiết* (không bắt buộc, không giới hạn độ dài): soạn bài học đầy đủ giống 12 thì. Có thanh chèn nhanh ký hiệu (tiêu đề mục, công thức, gạch đầu dòng, ý đánh số, ví dụ kèm nghĩa) và hướng dẫn cách viết. Cột bên phải có thêm khung *Xem trước bài học* cập nhật khi gõ, hiển thị giống màn Chi tiết. Xóa hết nội dung rồi lưu thì cấu trúc không còn bài học.
*   **Biểu mẫu mở ra trống:** Các giá trị điền sẵn trong thiết kế chỉ là dữ liệu mẫu, ứng dụng hiển thị chữ gợi ý (placeholder) thay vì điền sẵn.
*   **Kiểm tra dữ liệu:** Bốn trường bắt buộc không được để trống (sau khi cắt khoảng trắng). Thiếu thì hiện "Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ." và không gửi. Giới hạn độ dài: tiêu đề 120, công thức 200 ký tự; mô tả và ví dụ không giới hạn.
*   **Lưu thành công:** Lưu cấu trúc vào bộ cá nhân, hiện thông báo "Đã lưu cấu trúc ngữ pháp!" rồi về Danh sách, mở sẵn tab *Các cấu trúc ngữ pháp* và thấy thẻ mới.

**Quy ước chung**
*   **Nhãn trạng thái thống nhất:** *Chưa học*, *Đang ôn*, *Đã học* ở cả ba màn hình. Thiết kế Stitch đang dùng "Đã nắm" ở Danh sách nhưng "Đã học" ở Chi tiết và Thêm, nên lấy "Đã học" (xuất hiện ở hai trong ba màn hình).
*   **Tiến độ trên Tổng quan:** Thẻ Ngữ pháp hiển thị "12 thì cơ bản & N cấu trúc của bạn" và dòng "Đang học: ... x/12 thì" đếm số thì có trạng thái *Đã học*. Cấu trúc cá nhân không tính vào mẫu số 12.
*   **Giới hạn:** Tối đa 200 cấu trúc cá nhân mỗi người dùng.
*   **Ngoài phạm vi v1:** Lọc theo nhóm thì (Hiện tại, Quá khứ, Tương lai), bài tập trắc nghiệm trong thẻ, nhiều ví dụ cho một cấu trúc, ghi chú lỗi thường gặp, nút luyện tập và thêm vào flashcard. Thiết kế Stitch không có giao diện cho các mục này.

### 4.6. Chat AI (Conversation Practice)
*   **Bắt đầu:** AI mời người học nêu chủ đề. Có 3 chủ đề gợi ý bấm chọn nhanh, mỗi chủ đề có tiếng Anh và nghĩa tiếng Việt.
*   **Đóng vai:** Người học nhập chủ đề (tiếng Việt hoặc tiếng Anh). AI đóng vai nhân vật phù hợp và trò chuyện bằng tiếng Anh. Phụ đề hiển thị "Nhân vật: ... • Chủ đề: ...".
*   **Gợi ý trả lời:** Sau mỗi lượt AI có 3 câu gợi ý kèm nghĩa tiếng Việt. Bấm gợi ý chỉ điền vào ô chat, không tự gửi.
*   **Trải nghiệm:** Trả lời hiển thị dần (streaming). Bong bóng người dùng bên phải, AI bên trái.
*   **Lịch sử:** Lưu hội thoại theo người dùng, xem lại và bắt đầu hội thoại mới.
*   **Lịch sử:** Người dùng xóa được từng hội thoại (có hộp thoại xác nhận). Mỗi hội thoại tối đa 100 tin nhắn; đến giới hạn thì báo "Hội thoại đã dài, hãy bắt đầu hội thoại mới".
*   **Giới hạn:** Tin nhắn tối đa 500 ký tự, 100 lượt mỗi ngày mỗi người. Mỗi tin nhắn gửi đi và mỗi lần bắt đầu hội thoại mới tính 1 lượt. Lượt tính theo ngày của người dùng. Khi AI lỗi: không trừ lượt, có nút gửi lại, không mất tin đã nhập. Hai thông báo khác nhau: người dùng hết lượt của mình ⇒ "Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai"; mọi dịch vụ AI miễn phí tạm hết lượt (mục 6.4) ⇒ "Tạm hết lượt, quay lại sau". Cả hai trường hợp không mất tin đã nhập.
*   **Sửa lỗi câu:** Khi câu tiếng Anh của người học sai ngữ pháp, chính tả hoặc dùng từ, dưới bong bóng của người học hiện ô *Sửa lỗi câu* gồm câu đã sửa và giải thích ngắn bằng tiếng Việt. Câu đúng thì không hiện. Thiếu chữ hoa hay dấu câu cuối không tính là lỗi. Mở lại hội thoại vẫn thấy các lời sửa.
*   **Ngữ cảnh:** AI giữ đúng nhân vật, chủ đề và mạch hội thoại trong suốt hội thoại: không chào lại, không hỏi lại câu đã hỏi. Để tiết kiệm chi phí AI chỉ đọc vài lượt gần nhất kèm một bản tóm tắt ngắn của cả hội thoại. Câu trả lời của AI ngắn (1–3 câu) để người học nói nhiều hơn.
*   **Quyền riêng tư:** Dưới ô chat luôn có dòng thông báo ở mục 6.2.

### 4.7. Dịch tiếng Anh (Translation)
*   **Hai chiều:** Anh sang Việt và Việt sang Anh, nút *Đảo chiều ngôn ngữ* đổi nhãn hai khung.
*   **Ô nhập:** Tối đa 500 ký tự có bộ đếm "x / 500", nút *Xóa văn bản* và nút nghe phát âm cho tiếng Anh.
*   **Kết quả:** Bấm *Dịch ngay*, bản dịch hiện ở khung bên phải, nút *Sao chép* đổi thành "Đã sao chép" trong 1,5 giây.
*   **Từ vựng nổi bật:** Các cặp từ và nghĩa rút ra từ câu dịch, có nút lưu vào danh mục.
*   **Hạn mức:** 100 lượt dịch mỗi ngày mỗi người, tính theo ngày của người dùng. Dịch lỗi thì không trừ lượt. Thông báo hết lượt như mục 4.6.
*   **Quyền riêng tư:** Dưới ô nhập luôn có dòng thông báo ở mục 6.2.

### 4.8. Shadowing (Speaking Practice)
*   **Bài luyện:** Chọn chủ đề *Giao tiếp công sở*, *IELTS Speaking*, *Hội thoại hàng ngày*. Có danh sách *Bài luyện khác*. Nội dung v1.1 gồm **9 bài** (3 chủ đề × 3 bài), mỗi bài 4–8 câu kèm nghĩa tiếng Việt, do dự án soạn sẵn; người dùng không tự thêm bài.
*   **Trình phát:** Nghe từng câu bằng giọng đọc mẫu tiếng Mỹ thu sẵn (tạo một lần bằng dịch vụ giọng nói AI), tốc độ **0.75x / 1.0x / 1.25x**. Câu đang phát được làm nổi. Nếu không tải được âm thanh mẫu thì dùng giọng có sẵn của trình duyệt.
*   **Transcript:** Mỗi câu có nghĩa tiếng Việt, nút ẩn/hiện nghĩa.
*   **Luyện từng câu:** Chọn một câu, nghe, bấm *Ghi âm nhại lại* (xin quyền micro, hiển thị "Đang ghi âm..."), nói theo và nhận điểm của câu đó. Bấm *Hoàn thành bài* để lưu điểm bài.
*   **Đánh giá:** Điểm **Phát âm**, **Tốc độ** và tổng phần trăm cho từng câu; điểm bài là trung bình các câu đã luyện. Chấm điểm ở mức xấp xỉ bằng công nghệ nhận dạng giọng nói của trình duyệt (chỉ Chrome và Edge). Điểm Ngữ điệu chưa có ở v1.
*   **Quyền riêng tư:** Trước lần ghi âm đầu tiên, hiện thông báo: âm thanh được xử lý bởi dịch vụ nhận dạng giọng nói của trình duyệt (Google hoặc Microsoft), Voca Smart không lưu bản ghi.

### 4.9. Tìm kiếm toàn cục (Search)
*   Ô tìm kiếm ở thanh trên cùng, placeholder "Tìm từ vựng, thì hoặc cấu trúc...".
*   Gõ đến đâu hiện gợi ý đến đó (ví dụ "resilient - Kiên cường", "Present Perfect - Thì hiện tại hoàn thành"), dùng được bàn phím.
*   Chỉ tìm trong từ vựng của chính người dùng và nội dung ngữ pháp.

### 4.10. Mục tiêu ngày, Streak & Cài đặt
*   **Mục tiêu ngày:** Mặc định 25 từ, người dùng đổi được trong khoảng 1–200. "Đã ôn" là số **từ khác nhau** được ôn trong ngày; một từ ôn nhiều lần chỉ tính 1.
*   **Ngày học:** Ngày có ít nhất một từ được ôn hoặc được thêm, hoặc có nộp một lượt luyện Shadowing (v1.1).
*   **Streak:** Số ngày học liên tiếp tính đến hôm nay (hoặc hôm qua nếu hôm nay chưa học). Ngày tính theo múi giờ người dùng, mặc định `Asia/Ho_Chi_Minh`.
*   **Cài đặt:** Tên hiển thị, mục tiêu ngày, múi giờ, chế độ sáng/tối, đổi mật khẩu (nhập mật khẩu cũ; các phiên đăng nhập khác bị đăng xuất), xóa tài khoản và toàn bộ dữ liệu (phải nhập lại mật khẩu).

### 4.11. Nhập bài học từ JSON (Import)
Chủ dự án học với gia sư AI (Mistral) theo lộ trình 90 buổi; sau mỗi buổi, gia sư xuất nội dung buổi đó thành file JSON định dạng `vocasmart-import` v1 (đặc tả đầy đủ: `docs/specs/SPEC-day-lessons-import.md`). Màn *Nhập bài học* đưa nội dung đó vào ứng dụng, không phải gõ tay.
*   **Một file là một buổi học:** số buổi, ngày học, các chủ đề từ vựng (mỗi chủ đề kèm danh sách từ), các thì hệ thống đã học trong buổi và các cấu trúc ngữ pháp kèm bài học chi tiết.
*   **Nguồn:** dán nội dung JSON (cách chính) hoặc chọn file `.json`. Ứng dụng tự bỏ khung ` ```json ` và chữ thừa quanh JSON.
*   **Xem trước trước khi ghi:** mỗi từ và mỗi cấu trúc có nhãn *Mới*, *Trùng*, *Cảnh báo* hoặc *Lỗi* kèm lý do. Dòng lỗi không được nhập, các dòng khác vẫn nhập.
*   **Danh mục theo chủ đề:** mỗi chủ đề từ vựng thành một danh mục mang tên chủ đề; đã có danh mục cùng tên thì dùng luôn. Người học đổi được sang danh mục có sẵn cho từng chủ đề.
*   **Từ đã có trong danh mục:** mặc định bỏ qua; có tùy chọn cập nhật nghĩa và ví dụ (không đổi lịch ôn).
*   **Nghĩa có phần trong ngoặc** (ví dụ "giới thiệu (bản thân ai đó)") bị cảnh báo vì làm chấm bài gõ nghĩa sai; tùy chọn *Bỏ phần trong ngoặc* bật sẵn.
*   **Ngữ pháp:** cấu trúc nhập vào là cấu trúc cá nhân; bài học chi tiết lưu nguyên văn. Cấu trúc trùng tên một trong 12 thì thì không tạo mới mà liên kết buổi học với thì đó.
*   **Nhập lại cùng buổi** gộp vào buổi cũ, không tạo bản sao. File đã nhập trước đó được báo "File này đã nhập lúc …".
*   **Lịch sử nhập và hoàn tác:** mỗi lần nhập có thể hoàn tác; hoàn tác xóa các từ và cấu trúc do lần nhập đó tạo, không đụng từ thêm tay.
*   **Giới hạn:** mỗi file tối đa 300 từ, 30 cấu trúc, 512 KB.

### 4.12. Học theo buổi (Lessons)
*   **Lộ trình:** đầu trang *Bài học* và thẻ *Lộ trình* ở Tổng quan hiện "Đang học: Buổi N / 90" và buổi tiếp theo cần nhập. Tiến độ tính theo **buổi đã nhập**, không theo ngày lịch, vì một buổi có thể kéo dài nhiều ngày.
*   **Danh sách buổi:** thẻ theo thứ tự buổi: số buổi, ngày học, tên các chủ đề, số từ, số cấu trúc, % từ đã thuộc, trạng thái buổi (*Chưa học*, *Đang học*, *Đã học*). Buổi còn thiếu giữa hai buổi đã nhập hiện thẻ mờ "Chưa nhập". Lọc theo trạng thái.
*   **Chi tiết buổi:** một bài học đầy đủ gồm *Từ mới* (nhóm theo chủ đề, có phát âm, từ loại, nghĩa, câu ví dụ, trạng thái từ), *Ngữ pháp* (toàn bộ bài học chi tiết, hiển thị như màn Chi tiết ngữ pháp) và *Thì đã học trong buổi* (liên kết tới trang thì). Có mục lục, nút buổi trước/sau và ba nút trạng thái buổi.
*   **Trạng thái tự đổi (Q63):** mở bộ luyện tập hoặc phiên ôn của buổi ⇒ *Chưa học* thành *Đang học*; làm xong bộ luyện tập từ 20 câu đúng từ 80% ⇒ *Đã học*. Người học vẫn bấm ba nút trạng thái để đổi tay.
*   **Ôn theo buổi:** nút *Ôn từ của buổi này* mở phiên Flashcard hoặc Gõ nghĩa chỉ gồm từ của buổi; màn Kiểm tra có thêm phạm vi *Theo buổi học*.
*   **Xóa buổi** giữ nguyên từ và cấu trúc (vẫn ôn, tìm kiếm được). Từ và cấu trúc nhập vào sửa, xóa như dữ liệu thêm tay.

### 4.13. Luyện tập theo buổi (Practice)
Spec: `docs/specs/SPEC-lesson-practice.md`.
*   **Mở từ chi tiết buổi:** nút *Luyện tập* mở `/lessons/:session/practice`. Chọn số câu: 20 (khoảng 10 phút), 50 (khoảng 25 phút, mặc định) hoặc 80 (khoảng 40 phút), tối đa 120. Một bộ dài đủ cho 30–45 phút luyện tập.
*   **Nội dung:** từ của buổi, câu ví dụ ngữ pháp của buổi và bài tập kiểu TOEIC soạn sẵn trong file bài học (trường `exercises`, nhập cùng bài học).
*   **Dạng bài, từ dễ tới khó:**
    *   *Nhận biết:* chọn nghĩa của từ; nghe từ (giọng đọc trình duyệt, chữ ẩn) rồi chọn nghĩa.
    *   *Vận dụng:* chọn từ theo nghĩa; điền từ vào câu ví dụ (kiểu Part 5); bài Part 5 soạn sẵn (ngữ pháp, từ loại, có lời giải); bài Part 2 soạn sẵn (nghe câu hỏi, chọn câu đáp).
    *   *Sản sinh:* gõ từ theo nghĩa (có gợi ý chữ cái đầu); nghe rồi gõ lại từ; xếp các từ thành câu ví dụ đúng.
*   **Phản hồi ngay:** đúng/sai, đáp án, câu ví dụ hoặc lời giải; phím 1–4 để chọn, Enter để kiểm tra và sang câu sau, có *Bỏ qua*. Hết bộ: điểm, điểm theo nhóm bài, danh sách câu sai, nút *Luyện lại* và *Về buổi học*.
*   **Không ảnh hưởng lịch ôn:** luyện tập là thực hành thêm, không đổi hộp ôn tập, streak hay mục tiêu ngày. Làm xong bộ thì lưu điểm cao nhất của buổi và có thể chuyển buổi sang *Đã học* (mục 4.12, Q63).
*   Đây là ngoại lệ có chủ đích với câu "ứng dụng không có dạng trắc nghiệm nhiều lựa chọn" ở mục 4.2: trắc nghiệm chỉ có trong Luyện tập theo buổi, màn Kiểm tra vẫn gõ nghĩa.

---

## 5. Thiết kế & Mỹ thuật (Visuals & Art Style)
*   **Phong cách:** Tối giản (Minimalism) kết hợp phân tầng bề mặt (Tonal Layering): nền sáng dịu mắt, khoảng trắng hào phóng, thẻ bo tròn mềm mại, đổ bóng cực nhẹ.
*   **Bảng màu:**
    *   *Chủ đạo:* Xanh ngọc lục bảo `#006948` (sáng) và `#68DBA9` (tối).
    *   *Nền:* `#F5FBF5` (sáng) và `#0F1511` (tối).
    *   *Điểm nhấn:* Vàng hổ phách `#F59E0B` cho streak và mốc hoàn thành. Màu thành công `#059669`.
*   **Font chữ:** **Outfit** cho tiêu đề, **Inter** cho nội dung, **JetBrains Mono** cho phiên âm, công thức ngữ pháp và số liệu. Số liệu dùng `tabular-nums`.
*   **Hình khối:** Thẻ bo 16px, ô nhập bo 12px, nút và chip dạng viên thuốc.
*   **Bố cục:** Thanh điều hướng trái 240px, vùng nội dung tối đa 1200px, lưới 12 cột, khoảng cách 24px.
*   **Chuyển động:** 120 ms cho đổi trạng thái, 220 ms cho mở lớp phủ. Tôn trọng `prefers-reduced-motion`.
*   **Giọng văn:** Thân thiện, rõ ràng, khích lệ nhưng không sáo rỗng. Viết hoa kiểu câu. Nhãn nút bắt đầu bằng động từ ("Ôn tập ngay", "Thêm từ mới").
*   **Nguồn thiết kế:** Stitch project `10672138087271458775`, xuất thành 19 file HTML trong `.stitch/designs/` (một số file là trạng thái khác nhau của cùng một màn hình) và design system trong `docs/DESIGN.md`.

---

## 6. Yêu cầu phi chức năng (Non-Functional Requirements)

### 6.1. Hiệu năng & Tương thích (Performance & Compatibility)
- **Tốc độ tải:** Trang chính tải dưới 2,5 giây (LCP) trên mạng 4G. Thao tác trong ứng dụng phản hồi dưới 200 ms. Token đầu tiên của chat dưới 3 giây.
- **Trình duyệt:** Ưu tiên Chrome và Edge bản mới nhất. Firefox và Safari dùng được; riêng Shadowing chỉ nghe được, ghi âm và chấm điểm chỉ có trên Chrome và Edge.
- **Màn hình:** Bản v1 chỉ cho máy tính để bàn (thiết kế Stitch rộng 1280px). Chưa hỗ trợ di động.

### 6.2. Bảo mật & Quyền riêng tư (Security & Privacy)
- Mật khẩu băm bằng argon2id. Phiên đăng nhập qua cookie `HttpOnly`, `Secure`, `SameSite=Lax`. Chống CSRF.
- Mọi truy vấn dữ liệu lọc theo người dùng đang đăng nhập, không có cách truy cập chéo dữ liệu bằng cách đoán ID.
- Văn bản gửi sang dịch vụ AI không kèm tên hay tên đăng nhập. Người dùng xóa được tài khoản và toàn bộ dữ liệu.
- Chat AI và Dịch dùng gói miễn phí của các dịch vụ AI bên thứ ba; nội dung người dùng nhập có thể được các dịch vụ đó dùng để cải thiện sản phẩm. Hai màn này luôn hiện: *"Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân."*
- Shadowing dùng nhận dạng giọng nói của trình duyệt; người dùng được thông báo trước khi ghi âm lần đầu (mục 4.8).

### 6.3. Trợ năng (Accessibility)
- Đạt WCAG 2.2 AA: dùng toàn bộ bằng bàn phím, nhãn `aria-label` đầy đủ, tương phản đủ, trạng thái không chỉ dựa vào màu.

### 6.4. Độ tin cậy & Chi phí AI
- Khi dịch vụ AI lỗi, phần từ vựng và kiểm tra vẫn dùng được.
- Có hạn mức AI theo người dùng và trần chi phí mỗi ngày cho toàn hệ thống. Vượt trần thì tạm tắt Chat AI và Dịch kèm thông báo thân thiện.
- Chỉ dùng gói miễn phí (không cần thẻ tín dụng) của nhiều dịch vụ AI, xếp theo thứ tự ưu tiên. Một dịch vụ hết lượt hoặc lỗi thì tự chuyển sang dịch vụ kế tiếp. Hết mọi dịch vụ thì báo "Tạm hết lượt, quay lại sau" và không trừ lượt.

### 6.5. Giới hạn dữ liệu (Data Limits)
| Mục | Giới hạn |
|---|---|
| Tên danh mục | 1 đến 60 ký tự |
| Mô tả danh mục | Tối đa 200 ký tự |
| Từ tiếng Anh | 1 đến 80 ký tự |
| Nghĩa tiếng Việt | 1 đến 200 ký tự |
| Câu ví dụ và nghĩa | Tối đa 300 ký tự |
| Số danh mục mỗi người | 300 (nâng từ 100 khi có nhập bài học, mỗi chủ đề là một danh mục) |
| Số từ mỗi người | 5.000 |
| Tên đăng nhập | 3 đến 30 ký tự, `a-z 0-9 . _` |
| Họ và tên | 1 đến 60 ký tự |
| Mật khẩu | 8 đến 128 ký tự |
| Mục tiêu ngày | 1 đến 200 từ |
| Ô tìm kiếm | Gợi ý từ 2 ký tự, tối đa 10 kết quả |
| Số cấu trúc ngữ pháp mỗi người | 200 |
| Tin nhắn mỗi hội thoại Chat AI | 100 |

---

## 7. Tiêu chí nghiệm thu (Acceptance Criteria)

Tiêu chí 1–7, 10 và 11 áp dụng cho v1.0. Tiêu chí 8 và 9 áp dụng cho v1.1. Tiêu chí 12 áp dụng cho Phase 9 (Nhập bài học, Học theo buổi).

1.  Người dùng có thể đăng ký, đăng nhập, đăng xuất. Chưa đăng nhập thì mọi trang trong ứng dụng đều chuyển về màn hình Đăng nhập.
2.  Hai người dùng khác nhau không thấy dữ liệu của nhau, kể cả khi đoán ID trong URL hoặc API.
3.  Người mới có thể tạo danh mục, thêm 10 từ và hoàn thành một phiên kiểm tra mà không cần hướng dẫn.
4.  Cả 5 chế độ kiểm tra (Flashcard, Theo ngày, Theo tuần, Ngẫu nhiên, Theo danh mục) chạy đúng, chấm bài đúng quy tắc, tự chuyển từ sau 3 giây.
5.  Trạng thái từ (Chưa nhớ / Cần ôn / Đã thuộc) và lịch ôn thay đổi đúng sau mỗi lần ôn. Mọi số trên Tổng quan khớp với dữ liệu thật.
6.  Tải lại trang giữa phiên kiểm tra không làm mất tiến độ.
7.  Ngữ pháp hiển thị đủ 12 thì cho mọi người dùng. Người dùng mới có danh sách cấu trúc trống, tự thêm, xem, sửa, xóa được cấu trúc của mình và không thấy cấu trúc của người khác. Trạng thái học lưu theo từng người.
8.  Chat AI đóng vai đúng chủ đề, có gợi ý trả lời, hiển thị dần, báo rõ khi hết hạn mức hoặc lỗi. Một dịch vụ AI hết lượt thì tự chuyển sang dịch vụ khác mà người dùng không phải làm gì. Dịch hoạt động hai chiều trong giới hạn 500 ký tự.
9.  Shadowing phát đúng tốc độ, ghi âm được và hiển thị điểm. Báo rõ khi từ chối micro hoặc trình duyệt không hỗ trợ.
10. Mọi màn hình dùng được bằng bàn phím, đạt kiểm tra trợ năng tự động không có lỗi nghiêm trọng, và khớp thiết kế Stitch.
11. Khi dịch vụ AI không dùng được, phần từ vựng và kiểm tra vẫn hoạt động bình thường.
12. Dán nguyên văn JSON một buổi học do Mistral xuất ⇒ xem trước, nhập được; mở lại buổi đó thấy đủ từ theo chủ đề, toàn bộ bài học ngữ pháp và thì liên kết; ôn được riêng từ của buổi; nhập lại không tạo bản sao; hoàn tác xóa đúng các mục đã nhập (mục 4.11, 4.12).

---

## 8. Giả định & Câu hỏi mở (Assumptions & Open Questions)

### 8.1. Điểm lệch trong thiết kế Stitch và cách xử lý
| # | Phát hiện | Xử lý |
|---|---|---|
| 1 | Số danh mục và số từ khác nhau giữa các màn hình (3, 4, 5 danh mục; 18, 6, 4 từ) | Đó là dữ liệu mẫu. Mọi con số do hệ thống tính từ dữ liệu thật. |
| 2 | "Theo tuần" và "Từ mới ngẫu nhiên" chưa có màn hình riêng | Dùng chung khung gõ nghĩa với phạm vi khác nhau (mục 4.4). |
| 3 | "Cần ôn" và "Chưa nhớ" không được định nghĩa riêng | Dùng bảng hộp Leitner ở mục 4.4. |
| 4 | Phụ đề Dịch ghi "phân tích cấu trúc câu", Chat ghi "sửa lỗi câu" nhưng không có giao diện | Dịch: để sau v1, sửa phụ đề cho khớp tính năng thật. Chat: đã có sửa lỗi câu (mục 4.6, 08/12/2026). |
| 5 | Dashboard hứa "lưu từ mới" từ màn Dịch nhưng màn Dịch chưa có nút lưu | Bổ sung nút lưu vào danh mục. |
| 6 | Bài Shadowing gợi ý ghi 3 phút, bài thật chỉ 48 giây | Thời lượng tính từ nội dung bài thật. |
| 7 | "Cụm động từ" có trong danh sách từ nhưng không có trong form thêm từ | Thêm vào form (6 từ loại). |
| 8 | Chưa có màn Cài đặt, trạng thái trống, trạng thái lỗi, xác nhận xóa | Thiết kế bổ sung trong quá trình làm. |
| 9 | Chuỗi UI có khoảng trắng thừa: "Chưa có tài khoản ?", "Sai rồi ! Nghĩa của từ là :" | Sửa theo chính tả tiếng Việt. |
| 10 | Icon thương hiệu khác nhau giữa sidebar và màn đăng nhập | Thống nhất một icon. |

### 8.2. Các câu hỏi đã quyết định

Các câu hỏi mở của bản PRD trước đã được chủ dự án trả lời. Chi tiết kỹ thuật và nhật ký đầy đủ các quyết định nằm trong `docs/TECH_ARCHITECTURE.md`.

| # | Câu hỏi | Quyết định |
|---|---|---|
| Q1 | Có cần "Quên mật khẩu"? | Không có ở v1. Người dùng đổi mật khẩu khi đã đăng nhập. |
| Q2 | Ứng dụng công khai hay chỉ cho nhóm nhỏ? | Nhóm nhỏ (dưới 50 người), đăng ký bằng mã mời; dự án cá nhân, phi thương mại. |
| Q3 | Phạm vi "Theo ngày" và "Theo tuần"? | Như bảng ở mục 4.4. |
| Q4 | Leitner hay SM-2? | Leitner, chỉ lên hộp khi từ đã đến hạn (mục 4.4). |
| Q5 | Shadowing có chấm Ngữ điệu? Chỉ Chrome/Edge? | Chỉ chấm Phát âm và Tốc độ, chỉ Chrome/Edge, luyện theo từng câu. |
| Q6 | Ngân sách AI mỗi tháng? | ~~Tối đa 20 USD, có trần chi phí.~~ Cập nhật 07/12/2026: chỉ dùng gói miễn phí không cần thẻ của nhiều nhà cung cấp, tự chuyển khi hết lượt (mục 6.4). Trần chi phí vẫn giữ để phòng khi sau này thêm gói trả phí. |
| Q7 | Ai soạn nội dung 12 thì và các bài Shadowing? | Claude soạn bản đầu, chủ dự án duyệt. |
| Q8 | Có chế độ tối ngay từ v1? | Có, ở v1.0. |
| Q9 | Có nhập/xuất từ vựng bằng CSV? | Không có CSV và không có xuất. Có nhập bài học bằng JSON `vocasmart-import` v1 (mục 4.11, quyết định 16/12/2026). |
| Q10 | Chat AI có cho chọn trình độ? | Không ở v1, AI tự điều chỉnh theo cách người dùng viết. |
| Q11 | Phát hành một lần hay chia giai đoạn? | Chia v1.0 (lõi) và v1.1 (Chat AI, Dịch, Shadowing), xem mục 2a. |
