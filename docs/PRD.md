# Voca Smart - Product Requirement Document (PRD)

## 1. Giới thiệu dự án (Project Overview)
**Voca Smart** là ứng dụng web học tiếng Anh dành cho nhiều người dùng, giúp người học xây dựng kho từ vựng riêng, ôn tập đúng lúc và luyện thêm ngữ pháp, dịch, hội thoại với AI và shadowing trong cùng một nơi.

Mỗi người học có một **tài khoản riêng**, tạo các **danh mục từ vựng** theo chủ đề (Giao tiếp công sở, IELTS Writing, Công nghệ & IT...), thêm từ mới và được nhắc ôn qua **Flashcard** hoặc các bài **kiểm tra gõ nghĩa**. Giao diện trẻ trung, tối giản, tông xanh ngọc lục bảo, font chữ lấy cảm hứng từ Stitch (Outfit, Inter, JetBrains Mono).

---

## 2. Đối tượng mục tiêu (Target Audience)
- **Sinh viên:** Cần mở rộng vốn từ cho học tập, thi IELTS, đọc tài liệu tiếng Anh.
- **Người đi làm:** Cần tiếng Anh giao tiếp công sở, họp, phỏng vấn, viết email.
- **Người tự học:** Muốn một công cụ nhẹ, không áp lực, giúp duy trì thói quen học mỗi ngày (streak, mục tiêu 25 từ/ngày).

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
*   **Đăng ký:** Nhập *Họ và tên*, *Tên đăng nhập*, *Mật khẩu*. Có nút hiện/ẩn mật khẩu. Thiếu trường nào thì báo lỗi bằng chữ rõ ràng. Đăng ký xong vào thẳng Tổng quan.
*   **Đăng nhập:** Bằng *Tên đăng nhập* và *Mật khẩu*. Sai thì báo chung "Tên đăng nhập hoặc mật khẩu không đúng", không tiết lộ sai trường nào.
*   **Nhiều người dùng:** Dữ liệu của mỗi người hoàn toàn riêng biệt. Người này không bao giờ thấy từ vựng, hội thoại hay kết quả của người khác.
*   **Quy tắc bổ sung:** Tên đăng nhập duy nhất, không phân biệt hoa thường. Mật khẩu tối thiểu 8 ký tự. Giới hạn số lần đăng nhập sai. Chưa có "Quên mật khẩu" ở v1.

### 4.2. Trang tổng quan học tập (Dashboard)
*   **Lời chào:** "Chào {tên}, hôm nay có {N} từ cần ôn" kèm ngày hiện tại.
*   **Tiến độ ngày:** "{đã ôn} / {mục tiêu} từ hôm nay", mục tiêu mặc định 25 từ.
*   **Khối Kiểm tra từ mới:** Chip chế độ (Flashcard, Theo ngày, Theo tuần, Ngẫu nhiên, Theo danh mục), thẻ flashcard mẫu, nút *Bắt đầu ôn Flashcard* và *Làm bài trắc nghiệm*.
*   **Khối Luyện tập kỹ năng:** 4 thẻ dẫn tới Ngữ pháp, Dịch, Shadowing, Chat AI, mỗi thẻ có một dòng trạng thái thật (ví dụ "Đang học: Hiện tại hoàn thành 8/12 thì").
*   **Danh mục từ mới:** Danh sách danh mục kèm số từ cần ôn và tổng số từ, link *Quản lý* và nút *Tạo danh mục mới*.
*   **Lịch học tập:** Lịch tháng đánh dấu ngày đã học, hiển thị "Ngày đã vào học X / Y ngày".
*   **Streak:** Số ngày học liên tiếp, hiển thị biểu tượng ngọn lửa ở thanh trên cùng.

### 4.3. Quản lý danh mục & từ vựng (Vocabulary)
*   **Danh mục:** Mỗi danh mục có *Tên* (bắt buộc) và *Mô tả ngắn* (tùy chọn). Khi tạo có thẻ xem trước theo thời gian thực. Tên không trùng trong cùng một người dùng. Sửa và xóa danh mục có hộp thoại xác nhận.
*   **Danh sách danh mục:** Hiển thị số từ, số từ cần ôn hôm nay và phần trăm đã thuộc. Bộ lọc **Tất cả**, **Cần ôn hôm nay**, **Đã thuộc**. Danh mục đã ôn xong hiện "Đã hoàn thành hôm nay". Nút **Ôn danh mục này** mở kiểm tra theo danh mục.
*   **Từ trong danh mục:** Mỗi dòng gồm nút loa phát âm, từ, từ loại kèm nghĩa, câu ví dụ, huy hiệu *Cần ôn* hoặc *Đã thuộc*, nút sửa. Phân trang 10 từ mỗi trang.
*   **Thêm từ mới:** Gồm *Danh mục*, *Từ tiếng Anh* (bắt buộc), *Từ loại* (Động từ, Danh từ, Tính từ, Trạng từ, Cụm động từ, Cụm từ), *Nghĩa tiếng Việt* (bắt buộc), *Câu ví dụ* và *Nghĩa câu ví dụ* (tùy chọn). Có thẻ xem trước từ, nút nghe phát âm và mục *Vừa thêm gần đây*. Có thể thêm nhanh bằng hộp thoại từ thanh trên cùng.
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

*   **Flashcard:** Mặt trước hiện từ, từ loại, danh mục và nút loa. Nhấn *Lật thẻ* để xem nghĩa và câu ví dụ. Người học tự chấm 3 mức: **Chưa nhớ**, **Cần ôn thêm**, **Đã thuộc**. Có tiến độ "k / N" và hàng đợi "Từ tiếp theo".
*   **Gõ nghĩa:** Hiện từ tiếng Anh, người học gõ nghĩa tiếng Việt rồi bấm *Kiểm tra*. Nút *Gợi ý* hiện câu ví dụ.
*   **Phản hồi:** Đúng thì hiện "Chính xác", sai thì hiện "Sai rồi! Nghĩa của từ là: ...". Khóa ô nhập, tự chuyển từ sau **3 giây** có bộ đếm ngược, hoặc bấm *Từ tiếp theo* để qua ngay.
*   **Kết quả phiên học:** Phần trăm đúng và số lượng Đã thuộc / Cần ôn / Chưa nhớ cập nhật theo thời gian thực.
*   **Tổng hợp kết quả:** Bảng gồm Từ, Nghĩa của từ, Nghĩa đã điền, Trạng thái (Đúng/Sai), phần trăm đúng và lời động viên. Nút *Ôn lại N từ sai* và *Bắt đầu lượt mới*.
*   **Trạng thái trống:** Khi không có từ trong phạm vi, hiện hướng dẫn "Thêm từ mới" hoặc "Chọn phạm vi khác".

**Quy tắc chấm bài gõ nghĩa:** Chuẩn hóa cả đáp án và câu trả lời (chữ thường, bỏ dấu tiếng Việt, bỏ dấu câu, gộp khoảng trắng). Đúng khi câu trả lời bằng một nghĩa chấp nhận, hoặc chứa trọn nghĩa đó. Chiều ngược lại (đáp án chứa câu trả lời) chỉ đúng khi câu trả lời dài từ 3 ký tự và chiếm từ 60% độ dài đáp án. Ô nhập rỗng là sai.

**Lịch ôn tập (hộp Leitner):**

| Hộp | Khoảng cách ôn | Trạng thái hiển thị |
|---|---|---|
| 0 | Cùng ngày | Chưa nhớ (từ mới và từ vừa sai) |
| 1 | 1 ngày | Cần ôn |
| 2 | 3 ngày | Cần ôn |
| 3 | 7 ngày | Đã thuộc |
| 4 | 14 ngày | Đã thuộc |
| 5 | 30 ngày | Đã thuộc |

Gõ nghĩa đúng hoặc flashcard "Đã thuộc" thì lên 1 hộp (tối đa hộp 5). Gõ nghĩa sai hoặc flashcard "Chưa nhớ" thì về hộp 0. Flashcard "Cần ôn thêm" giữ nguyên hộp, tối thiểu hộp 1. Từ **đến hạn hôm nay** khi `next_review_at` nằm trong hôm nay theo múi giờ của người dùng.

### 4.5. Ngữ pháp tiếng Anh (Grammar)
Phần Ngữ pháp gồm 3 màn hình: **Danh sách**, **Chi tiết cấu trúc** và **Thêm cấu trúc**. Người học xem **12 thì tiếng Anh có sẵn** và tự xây dựng **bộ cấu trúc ngữ pháp cá nhân** của mình.

**Nguồn nội dung**
*   **12 thì tiếng Anh (hệ thống):** Do dự án soạn sẵn, đúng chuyên môn, có công thức, mô tả và ví dụ. Mọi người dùng đều thấy đủ 12 thì, chỉ xem, không sửa hay xóa được.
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
*   **Thông tin hiển thị:** *Phân loại* (Các thì tiếng Anh hoặc Các cấu trúc ngữ pháp), *Trạng thái* (huy hiệu), *Tiêu đề* dạng "Tên tiếng Việt (Tên tiếng Anh)", *Công thức* (font mono), *Mô tả* và *Ví dụ* (câu tiếng Anh, xuống dòng là nghĩa tiếng Việt trong ngoặc đơn).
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
*   **Biểu mẫu mở ra trống:** Các giá trị điền sẵn trong thiết kế chỉ là dữ liệu mẫu, ứng dụng hiển thị chữ gợi ý (placeholder) thay vì điền sẵn.
*   **Kiểm tra dữ liệu:** Bốn trường bắt buộc không được để trống (sau khi cắt khoảng trắng). Thiếu thì hiện "Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ." và không gửi. Giới hạn độ dài: tiêu đề 120, công thức 200, mô tả 500, ví dụ 500 ký tự.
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
*   **Giới hạn:** Tin nhắn tối đa 500 ký tự, 100 tin mỗi ngày mỗi người. Khi AI lỗi có nút gửi lại, không mất tin đã nhập.

### 4.7. Dịch tiếng Anh (Translation)
*   **Hai chiều:** Anh sang Việt và Việt sang Anh, nút *Đảo chiều ngôn ngữ* đổi nhãn hai khung.
*   **Ô nhập:** Tối đa 500 ký tự có bộ đếm "x / 500", nút *Xóa văn bản* và nút nghe phát âm cho tiếng Anh.
*   **Kết quả:** Bấm *Dịch ngay*, bản dịch hiện ở khung bên phải, nút *Sao chép* đổi thành "Đã sao chép" trong 1,5 giây.
*   **Từ vựng nổi bật:** Các cặp từ và nghĩa rút ra từ câu dịch, có nút lưu vào danh mục.
*   **Hạn mức:** 100 lượt dịch mỗi ngày mỗi người.

### 4.8. Shadowing (Speaking Practice)
*   **Bài luyện:** Chọn chủ đề *Giao tiếp công sở*, *IELTS Speaking*, *Hội thoại hàng ngày*. Có danh sách *Bài luyện khác*.
*   **Trình phát:** Nghe từng câu với giọng Mỹ, tốc độ **0.75x / 1.0x / 1.25x**. Câu đang phát được làm nổi.
*   **Transcript:** Mỗi câu có nghĩa tiếng Việt, nút ẩn/hiện nghĩa.
*   **Ghi âm nhại lại:** Xin quyền micro, hiển thị "Đang ghi âm...".
*   **Đánh giá:** Điểm **Phát âm**, **Tốc độ** và tổng phần trăm. Chấm điểm ở mức xấp xỉ bằng công nghệ nhận dạng giọng nói của trình duyệt (chỉ Chrome và Edge). Điểm Ngữ điệu chưa có ở v1.

### 4.9. Tìm kiếm toàn cục (Search)
*   Ô tìm kiếm ở thanh trên cùng, placeholder "Tìm từ vựng, thì hoặc cấu trúc...".
*   Gõ đến đâu hiện gợi ý đến đó (ví dụ "resilient - Kiên cường", "Present Perfect - Thì hiện tại hoàn thành"), dùng được bàn phím.
*   Chỉ tìm trong từ vựng của chính người dùng và nội dung ngữ pháp.

### 4.10. Mục tiêu ngày, Streak & Cài đặt
*   **Mục tiêu ngày:** Mặc định 25 từ, người dùng đổi được.
*   **Ngày học:** Ngày có ít nhất một từ được ôn hoặc được thêm.
*   **Streak:** Số ngày học liên tiếp tính đến hôm nay (hoặc hôm qua nếu hôm nay chưa học). Ngày tính theo múi giờ người dùng, mặc định `Asia/Ho_Chi_Minh`.
*   **Cài đặt:** Tên hiển thị, mục tiêu ngày, múi giờ, chế độ sáng/tối, đổi mật khẩu, xóa tài khoản và toàn bộ dữ liệu.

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
*   **Nguồn thiết kế:** 17 màn hình trong Stitch project `10672138087271458775`.

---

## 6. Yêu cầu phi chức năng (Non-Functional Requirements)

### 6.1. Hiệu năng & Tương thích (Performance & Compatibility)
- **Tốc độ tải:** Trang chính tải dưới 2,5 giây (LCP) trên mạng 4G. Thao tác trong ứng dụng phản hồi dưới 200 ms. Token đầu tiên của chat dưới 3 giây.
- **Trình duyệt:** Ưu tiên Chrome và Edge bản mới nhất. Firefox và Safari dùng được, trừ Shadowing.
- **Màn hình:** Bản v1 chỉ cho máy tính để bàn (thiết kế Stitch rộng 1280px). Chưa hỗ trợ di động.

### 6.2. Bảo mật & Quyền riêng tư (Security & Privacy)
- Mật khẩu băm bằng argon2id. Phiên đăng nhập qua cookie `HttpOnly`, `Secure`, `SameSite=Lax`. Chống CSRF.
- Mọi truy vấn dữ liệu lọc theo người dùng đang đăng nhập, không có cách truy cập chéo dữ liệu bằng cách đoán ID.
- Văn bản gửi sang dịch vụ AI không kèm tên hay tên đăng nhập. Người dùng xóa được tài khoản và toàn bộ dữ liệu.

### 6.3. Trợ năng (Accessibility)
- Đạt WCAG 2.2 AA: dùng toàn bộ bằng bàn phím, nhãn `aria-label` đầy đủ, tương phản đủ, trạng thái không chỉ dựa vào màu.

### 6.4. Độ tin cậy & Chi phí AI
- Khi dịch vụ AI lỗi, phần từ vựng và kiểm tra vẫn dùng được.
- Có hạn mức AI theo người dùng và trần chi phí mỗi ngày cho toàn hệ thống. Vượt trần thì tạm tắt Chat AI và Dịch kèm thông báo thân thiện.

### 6.5. Giới hạn dữ liệu (Data Limits)
| Mục | Giới hạn |
|---|---|
| Tên danh mục | 1 đến 60 ký tự |
| Mô tả danh mục | Tối đa 200 ký tự |
| Từ tiếng Anh | 1 đến 80 ký tự |
| Nghĩa tiếng Việt | 1 đến 200 ký tự |
| Câu ví dụ và nghĩa | Tối đa 300 ký tự |
| Số danh mục mỗi người | 100 |
| Số từ mỗi người | 5.000 |

---

## 7. Tiêu chí nghiệm thu (Acceptance Criteria)
1.  Người dùng có thể đăng ký, đăng nhập, đăng xuất. Chưa đăng nhập thì mọi trang trong ứng dụng đều chuyển về màn hình Đăng nhập.
2.  Hai người dùng khác nhau không thấy dữ liệu của nhau, kể cả khi đoán ID trong URL hoặc API.
3.  Người mới có thể tạo danh mục, thêm 10 từ và hoàn thành một phiên kiểm tra mà không cần hướng dẫn.
4.  Cả 5 chế độ kiểm tra (Flashcard, Theo ngày, Theo tuần, Ngẫu nhiên, Theo danh mục) chạy đúng, chấm bài đúng quy tắc, tự chuyển từ sau 3 giây.
5.  Trạng thái từ (Chưa nhớ / Cần ôn / Đã thuộc) và lịch ôn thay đổi đúng sau mỗi lần ôn. Mọi số trên Tổng quan khớp với dữ liệu thật.
6.  Tải lại trang giữa phiên kiểm tra không làm mất tiến độ.
7.  Ngữ pháp hiển thị đủ 12 thì cho mọi người dùng. Người dùng mới có danh sách cấu trúc trống, tự thêm, xem, sửa, xóa được cấu trúc của mình và không thấy cấu trúc của người khác. Trạng thái học lưu theo từng người.
8.  Chat AI đóng vai đúng chủ đề, có gợi ý trả lời, hiển thị dần, báo rõ khi hết hạn mức hoặc lỗi. Dịch hoạt động hai chiều trong giới hạn 500 ký tự.
9.  Shadowing phát đúng tốc độ, ghi âm được và hiển thị điểm. Báo rõ khi từ chối micro hoặc trình duyệt không hỗ trợ.
10. Mọi màn hình dùng được bằng bàn phím, đạt kiểm tra trợ năng tự động không có lỗi nghiêm trọng, và khớp thiết kế Stitch.
11. Khi dịch vụ AI không dùng được, phần từ vựng và kiểm tra vẫn hoạt động bình thường.

---

## 8. Giả định & Câu hỏi mở (Assumptions & Open Questions)

### 8.1. Điểm lệch trong thiết kế Stitch và cách xử lý
| # | Phát hiện | Xử lý |
|---|---|---|
| 1 | Số danh mục và số từ khác nhau giữa các màn hình (3, 4, 5 danh mục; 18, 6, 4 từ) | Đó là dữ liệu mẫu. Mọi con số do hệ thống tính từ dữ liệu thật. |
| 2 | "Theo tuần" và "Từ mới ngẫu nhiên" chưa có màn hình riêng | Dùng chung khung gõ nghĩa với phạm vi khác nhau (mục 4.4). |
| 3 | "Cần ôn" và "Chưa nhớ" không được định nghĩa riêng | Dùng bảng hộp Leitner ở mục 4.4. |
| 4 | Phụ đề Dịch ghi "phân tích cấu trúc câu", Chat ghi "sửa lỗi câu" nhưng không có giao diện | Để sau v1, sửa phụ đề cho khớp tính năng thật. |
| 5 | Dashboard hứa "lưu từ mới" từ màn Dịch nhưng màn Dịch chưa có nút lưu | Bổ sung nút lưu vào danh mục. |
| 6 | Bài Shadowing gợi ý ghi 3 phút, bài thật chỉ 48 giây | Thời lượng tính từ nội dung bài thật. |
| 7 | "Cụm động từ" có trong danh sách từ nhưng không có trong form thêm từ | Thêm vào form (6 từ loại). |
| 8 | Chưa có màn Cài đặt, trạng thái trống, trạng thái lỗi, xác nhận xóa | Thiết kế bổ sung trong quá trình làm. |
| 9 | Chuỗi UI có khoảng trắng thừa: "Chưa có tài khoản ?", "Sai rồi ! Nghĩa của từ là :" | Sửa theo chính tả tiếng Việt. |
| 10 | Icon thương hiệu khác nhau giữa sidebar và màn đăng nhập | Thống nhất một icon. |

### 8.2. Câu hỏi mở (cần chủ dự án xác nhận)
| # | Câu hỏi | Mặc định nếu không trả lời |
|---|---|---|
| Q1 | Có cần "Quên mật khẩu"? Nếu có phải thu email. | Không có ở v1. Người dùng đổi mật khẩu khi đã đăng nhập. |
| Q2 | Ứng dụng công khai hay chỉ cho nhóm nhỏ? | Công khai, có giới hạn mạnh. |
| Q3 | Phạm vi "Theo ngày" và "Theo tuần" đúng như mục 4.4? | Như bảng ở mục 4.4. |
| Q4 | Dùng hộp Leitner hay thuật toán khác (SM-2)? | Leitner, dễ giải thích. |
| Q5 | Shadowing có cần chấm Ngữ điệu? Chấp nhận chỉ chạy trên Chrome/Edge? | Chỉ chấm Phát âm và Tốc độ, chỉ Chrome/Edge. |
| Q6 | Ngân sách AI mỗi tháng? | 20 USD, có trần chi phí. |
| Q7 | Ai soạn nội dung 12 thì và các bài Shadowing? | Claude soạn bản đầu, chủ dự án duyệt. |
| Q8 | Có cần chế độ tối ngay từ v1? | Có, vì token màu đã có sẵn. |
| Q9 | Có cần nhập/xuất từ vựng bằng CSV? | Không có ở v1. |
| Q10 | Chat AI có cho chọn trình độ (A2 đến C1)? | Không ở v1, AI tự điều chỉnh theo cách người dùng viết. |
