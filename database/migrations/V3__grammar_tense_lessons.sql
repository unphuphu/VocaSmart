-- V3: bài học chi tiết cho 12 thì hệ thống (PRD 4.5, kiến trúc mục 4.3 và 7.4, Q46).
--
-- * Thêm cột details kiểu text, không giới hạn độ dài. Cấu trúc cá nhân (CUSTOM) để null.
-- * description / example giữ nguyên vai trò: mô tả ngắn và một ví dụ cho thẻ danh sách.
-- * details là văn bản thuần, mỗi dòng mở đầu bằng một ký hiệu (frontend dựng giao diện theo ký hiệu,
--   không hiểu HTML hay Markdown):
--     "## "  tiêu đề mục        "| "  dòng công thức (font mono)
--     "- "   gạch đầu dòng       "> "  câu ví dụ tiếng Anh
--     "= "   nghĩa tiếng Việt của câu ví dụ ngay trên   "1. "  ý chính được đánh số
--     dòng khác: đoạn văn; dòng trống: bỏ qua.
-- * Bỏ ký tự CR (nếu Git đổi file sang CRLF) và xuống dòng thừa hai đầu để nội dung giống nhau ở mọi máy.
-- * update theo id cố định của V2 nên chạy lại script không sinh lỗi hay bản sao.

alter table grammar_topic add column if not exists details text;

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì hiện tại đơn (Present Simple) diễn tả những điều đúng một cách chung, không gắn với một thời điểm cụ thể: thói quen, sự thật hiển nhiên, trạng thái lâu dài và lịch trình cố định. Đây là thì được dùng nhiều nhất trong tiếng Anh và là nền tảng để học các thì khác.

## Cấu trúc với động từ thường
| (+) S + V(s/es) + O
| (−) S + do/does + not + V-inf + O
| (?) Do/Does + S + V-inf + O?
- I, you, we, they và chủ ngữ số nhiều: động từ giữ nguyên mẫu, trợ động từ là do.
- He, she, it và chủ ngữ số ít (my mother, the company): động từ thêm s/es, trợ động từ là does.
- Khi đã có do/does, động từ chính trở về nguyên mẫu: She doesn't work (không viết doesn't works).
- Dạng rút gọn: do not = don't, does not = doesn't.
> She works in a bank.
= Cô ấy làm việc ở ngân hàng.
> They don't eat meat.
= Họ không ăn thịt.
> Does he speak Japanese? – Yes, he does. / No, he doesn't.
= Anh ấy có nói tiếng Nhật không? – Có. / Không.

## Cấu trúc với động từ to be
| (+) S + am/is/are + N/Adj
| (−) S + am/is/are + not + N/Adj
| (?) Am/Is/Are + S + N/Adj?
- I đi với am; he, she, it và chủ ngữ số ít đi với is; you, we, they và chủ ngữ số nhiều đi với are.
- Câu có to be không dùng do/does: Are you tired? (không nói Do you be tired?).
> I am a student, and my sister is a nurse.
= Tôi là sinh viên, còn chị tôi là y tá.
> Are your parents at home?
= Bố mẹ bạn có ở nhà không?

## Câu hỏi có từ để hỏi (Wh-)
| Wh- + do/does + S + V-inf?
| Wh- + am/is/are + S + ...?
> Where do you live?
= Bạn sống ở đâu?
> What time does the train leave?
= Mấy giờ tàu chạy?
- Khi Who hoặc What làm chủ ngữ, không dùng do/does và động từ chia theo ngôi thứ ba số ít.
> Who lives in this house?
= Ai sống trong ngôi nhà này?

## Quy tắc thêm s/es
- Hầu hết động từ thêm s: work → works, play → plays, read → reads.
- Tận cùng bằng o, s, ss, sh, ch, x, z thì thêm es: go → goes, do → does, watch → watches, fix → fixes, miss → misses.
- Tận cùng bằng phụ âm + y: đổi y thành i rồi thêm es: study → studies, try → tries. Nguyên âm + y giữ nguyên: play → plays, buy → buys.
- Bất quy tắc: have → has.
- Phát âm đuôi s/es: /s/ sau các âm vô thanh /p, t, k, f, θ/ (stops, wants, looks); /ɪz/ sau /s, z, ʃ, tʃ, dʒ/ (misses, washes, watches, changes); /z/ trong các trường hợp còn lại (plays, reads, goes).

## Cách dùng
1. Thói quen, hành động lặp đi lặp lại.
> I usually get up at 6 a.m.
= Tôi thường dậy lúc 6 giờ sáng.
> He goes to the gym three times a week.
= Anh ấy đến phòng tập ba lần một tuần.
2. Sự thật hiển nhiên, chân lý, quy luật tự nhiên.
> Water boils at 100 degrees Celsius.
= Nước sôi ở 100 độ C.
> The Earth goes around the Sun.
= Trái Đất quay quanh Mặt Trời.
3. Trạng thái hoặc tình huống lâu dài, ổn định.
> My parents live in Hue.
= Bố mẹ tôi sống ở Huế.
> She works as an accountant.
= Cô ấy làm kế toán.
4. Lịch trình, thời gian biểu cố định (tàu xe, chương trình, lịch học), kể cả khi nói về tương lai.
> The flight departs at 7:45 tomorrow morning.
= Chuyến bay khởi hành lúc 7 giờ 45 sáng mai.
> The course starts next Monday.
= Khóa học bắt đầu vào thứ Hai tới.
5. Động từ chỉ trạng thái (stative verbs) như know, believe, like, love, hate, want, need, prefer, understand, belong, own, seem: dùng hiện tại đơn thay cho hiện tại tiếp diễn, kể cả khi nói về ngay lúc này.
> I don't understand this question.
= Tôi không hiểu câu hỏi này.
> This bag belongs to my brother.
= Cái túi này là của anh tôi.
6. Trong mệnh đề thời gian (when, as soon as, before, after, until) và mệnh đề if của câu điều kiện loại 1 khi nói về tương lai.
> I will call you when I arrive.
= Tôi sẽ gọi cho bạn khi tôi đến nơi.
> If it rains, we will stay at home.
= Nếu trời mưa, chúng tôi sẽ ở nhà.
7. Hướng dẫn, chỉ đường, bình luận thể thao, tóm tắt nội dung phim hay truyện, tiêu đề báo.
> You turn left at the traffic lights, and the shop is on your right.
= Bạn rẽ trái ở đèn giao thông, cửa hàng nằm bên tay phải.
> In the film, a young girl travels back in time.
= Trong phim, một cô gái trẻ du hành ngược thời gian.

## Dấu hiệu nhận biết
- Trạng từ tần suất: always, usually, often, frequently, sometimes, occasionally, seldom, rarely, hardly ever, never.
- Cụm chỉ tần suất: every day/week/month/year, once a week, twice a month, three times a year, on Mondays, in the morning.
- Vị trí trạng từ tần suất: đứng trước động từ thường (She often reads) nhưng đứng sau to be (She is often late).

## Phân biệt với hiện tại tiếp diễn
- Hiện tại đơn: điều thường xuyên, lâu dài. Hiện tại tiếp diễn: điều đang diễn ra lúc nói hoặc chỉ mang tính tạm thời.
> I work in Hanoi, but this month I am working in Da Nang.
= Tôi làm việc ở Hà Nội, nhưng tháng này tôi đang làm ở Đà Nẵng.

## Lỗi thường gặp
- Quên s/es với ngôi thứ ba số ít. Sai: She live here. Đúng: She lives here.
- Thêm s sau does/doesn't. Sai: Does he works? Đúng: Does he work?
- Dùng to be cùng động từ thường. Sai: I am go to school. Đúng: I go to school.
- Chia tiếp diễn với động từ trạng thái. Sai: I am knowing the answer. Đúng: I know the answer.
- Dùng will trong mệnh đề thời gian. Sai: When he will come, ... Đúng: When he comes, ...
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000001' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì hiện tại tiếp diễn (Present Continuous, còn gọi là Present Progressive) diễn tả hành động đang xảy ra ngay lúc nói hoặc trong khoảng thời gian quanh hiện tại, mang tính tạm thời và chưa kết thúc. Thì này còn dùng cho kế hoạch đã sắp xếp chắc chắn trong tương lai gần.

## Cấu trúc
| (+) S + am/is/are + V-ing
| (−) S + am/is/are + not + V-ing
| (?) Am/Is/Are + S + V-ing?
| Wh- + am/is/are + S + V-ing?
- I đi với am; he, she, it và chủ ngữ số ít đi với is; you, we, they và chủ ngữ số nhiều đi với are.
- Dạng rút gọn: I'm, you're, he's, isn't, aren't. Không có dạng amn't, phủ định của I am rút gọn là I'm not.
> She is cooking dinner now.
= Bây giờ cô ấy đang nấu bữa tối.
> They aren't watching TV; they are playing games.
= Họ không xem tivi, họ đang chơi điện tử.
> Are you listening to me? – Yes, I am. / No, I'm not.
= Bạn có đang nghe tôi nói không? – Có. / Không.
> What are you doing?
= Bạn đang làm gì vậy?

## Quy tắc thêm -ing
- Hầu hết động từ thêm -ing: read → reading, go → going, study → studying.
- Tận cùng bằng e câm: bỏ e rồi thêm -ing: make → making, write → writing. Ngoại lệ: be → being, see → seeing, agree → agreeing.
- Tận cùng bằng ie: đổi ie thành y rồi thêm -ing: lie → lying, die → dying, tie → tying.
- Động từ một âm tiết tận cùng bằng phụ âm – nguyên âm – phụ âm: gấp đôi phụ âm cuối: run → running, sit → sitting, stop → stopping. Không gấp đôi w, x, y: fix → fixing, play → playing, snow → snowing.
- Động từ hai âm tiết có trọng âm ở âm tiết cuối cũng gấp đôi: begin → beginning, prefer → preferring. Trọng âm ở âm tiết đầu thì không: visit → visiting, listen → listening. Riêng l cuối: Anh–Anh gấp đôi (travelling), Anh–Mỹ không (traveling).

## Cách dùng
1. Hành động đang diễn ra tại thời điểm nói.
> Look! The baby is sleeping.
= Nhìn kìa! Em bé đang ngủ.
> I'm talking on the phone. Can I call you back?
= Tôi đang nghe điện thoại. Tôi gọi lại cho bạn sau được không?
2. Hành động đang diễn ra trong giai đoạn hiện tại, không nhất thiết đúng lúc nói.
> I'm reading a very interesting book these days.
= Dạo này tôi đang đọc một cuốn sách rất hay.
> She is studying for her master's degree.
= Cô ấy đang học thạc sĩ.
3. Tình huống tạm thời, khác với thường lệ.
> He usually drives to work, but this week he is taking the bus.
= Anh ấy thường lái xe đi làm, nhưng tuần này anh ấy đi xe buýt.
4. Kế hoạch, sự sắp xếp chắc chắn trong tương lai gần (đã hẹn, đã đặt chỗ, thường kèm mốc thời gian).
> We are meeting the client at 3 p.m. tomorrow.
= Chúng tôi sẽ gặp khách hàng lúc 3 giờ chiều mai.
> I'm flying to Singapore next Friday.
= Thứ Sáu tới tôi bay sang Singapore.
5. Sự thay đổi, phát triển dần dần (thường với get, become, change, grow, increase, improve).
> The weather is getting colder.
= Thời tiết đang trở lạnh hơn.
> Your English is improving a lot.
= Tiếng Anh của bạn đang tiến bộ nhiều.
6. Phàn nàn về một hành động lặp lại gây khó chịu, đi với always, constantly, forever.
> He is always leaving his clothes on the floor!
= Anh ta lúc nào cũng vứt quần áo dưới sàn!

## Động từ không chia tiếp diễn (stative verbs)
- Động từ chỉ trạng thái thường không dùng ở dạng tiếp diễn: know, understand, believe, remember, forget, mean, like, love, hate, prefer, want, need, wish, belong, own, possess, seem, contain, consist.
- Động từ tri giác thường không chia tiếp diễn khi chỉ cảm nhận tự nhiên: see, hear, smell, taste, feel. Người bản xứ hay dùng can see, can hear.
- Một số động từ có hai nghĩa: nghĩa trạng thái thì không chia tiếp diễn, nghĩa hành động thì được.
> I think she is right. / I'm thinking about the problem.
= Tôi nghĩ cô ấy đúng (ý kiến). / Tôi đang suy nghĩ về vấn đề đó (hành động).
> He has two cars. / He is having lunch.
= Anh ấy có hai chiếc xe (sở hữu). / Anh ấy đang ăn trưa (hành động).
> This soup tastes good. / The chef is tasting the soup.
= Món súp này ngon (có vị). / Đầu bếp đang nếm súp (hành động).

## Dấu hiệu nhận biết
- now, right now, at the moment, at present, currently, at this time, these days, nowadays, this week/month/year, today.
- Câu mệnh lệnh gây chú ý đứng trước: Look!, Listen!, Be quiet!, Watch out!
- Tương lai gần kèm mốc thời gian: tonight, tomorrow, this weekend, next week.

## Phân biệt với hiện tại đơn
> Water boils at 100°C. / The water is boiling, turn off the stove.
= Nước sôi ở 100°C (sự thật). / Nước đang sôi, tắt bếp đi (đang xảy ra).
> The train leaves at 8:00. / I'm leaving at 8:00.
= Tàu chạy lúc 8 giờ (lịch trình cố định). / Tôi sẽ đi lúc 8 giờ (kế hoạch cá nhân).

## Lỗi thường gặp
- Thiếu to be. Sai: She cooking now. Đúng: She is cooking now.
- Chia tiếp diễn với động từ trạng thái. Sai: I am wanting a coffee. Đúng: I want a coffee.
- Sai chính tả -ing. Sai: writeing, runing, lieing. Đúng: writing, running, lying.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000002' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì hiện tại hoàn thành (Present Perfect) nối quá khứ với hiện tại: hành động đã xảy ra ở một thời điểm không xác định trong quá khứ nhưng kết quả hoặc ý nghĩa của nó vẫn liên quan đến hiện tại, hoặc hành động, trạng thái bắt đầu trong quá khứ và kéo dài đến bây giờ. Người nói quan tâm đến kết quả, trải nghiệm hay khoảng thời gian, không quan tâm chính xác việc xảy ra khi nào.

## Cấu trúc
| (+) S + have/has + V3/ed
| (−) S + have/has + not + V3/ed
| (?) Have/Has + S + V3/ed?
| Wh- + have/has + S + V3/ed?
- I, you, we, they và chủ ngữ số nhiều dùng have; he, she, it và chủ ngữ số ít dùng has.
- Dạng rút gọn: I've, she's, haven't, hasn't. She's có thể là she is hoặc she has, xem động từ đi sau để phân biệt: she's gone = she has gone.
- V3 (quá khứ phân từ): động từ có quy tắc thêm -ed (work → worked); động từ bất quy tắc phải học cột 3 (go → gone, see → seen, write → written, be → been).
> I have finished my homework.
= Tôi đã làm xong bài tập về nhà.
> She hasn't called me yet.
= Cô ấy vẫn chưa gọi cho tôi.
> Have you ever been to Japan? – Yes, I have. / No, I haven't.
= Bạn đã từng đến Nhật chưa? – Rồi. / Chưa.
> How long have you known him?
= Bạn quen anh ấy bao lâu rồi?

## Cách dùng
1. Hành động, trạng thái bắt đầu trong quá khứ và kéo dài đến hiện tại (thường với for, since, how long), nhất là với động từ trạng thái.
> We have lived in this house for ten years.
= Chúng tôi đã sống trong ngôi nhà này được mười năm.
> She has been a teacher since 2015.
= Cô ấy làm giáo viên từ năm 2015.
2. Trải nghiệm tính đến hiện tại (đã từng, chưa từng), không nói thời điểm.
> I have visited Paris twice.
= Tôi đã đến Paris hai lần.
> He has never eaten sushi.
= Anh ấy chưa bao giờ ăn sushi.
3. Hành động vừa xảy ra, kết quả còn thấy ở hiện tại.
> I have lost my keys, so I can't get in.
= Tôi làm mất chìa khóa rồi nên không vào nhà được.
> The price of petrol has gone up.
= Giá xăng đã tăng.
4. Hành động xảy ra trong một khoảng thời gian chưa kết thúc (today, this week, this year).
> I have drunk three cups of coffee this morning.
= Sáng nay tôi đã uống ba cốc cà phê (buổi sáng chưa hết).
5. Đưa tin mới, thông báo. Khi kể chi tiết sau đó thì chuyển sang quá khứ đơn.
> The Prime Minister has arrived in Hanoi. He landed at 9 a.m.
= Thủ tướng đã đến Hà Nội. Ông hạ cánh lúc 9 giờ sáng.
6. Sau so sánh nhất và sau cấu trúc It/This is the first (second, third...) time.
> This is the best film I have ever seen.
= Đây là bộ phim hay nhất tôi từng xem.
> It's the first time I have driven a car.
= Đây là lần đầu tiên tôi lái ô tô.

## Since và for
- for + khoảng thời gian: for two hours, for three days, for a long time, for ages.
- since + mốc thời gian: since 9 o'clock, since Monday, since 2020, since I was a child. Mệnh đề sau since chia quá khứ đơn.
> I haven't seen her since we left school.
= Tôi không gặp cô ấy từ khi chúng tôi ra trường.

## Already, yet, just, ever, never
- already (rồi): câu khẳng định, đứng giữa have và V3 hoặc cuối câu.
- yet (chưa, ... chưa?): câu phủ định và câu hỏi, đứng cuối câu.
- just (vừa mới): đứng giữa have và V3.
- ever (đã từng): thường dùng trong câu hỏi. never (chưa bao giờ): đã mang nghĩa phủ định, không dùng thêm not.
> I have just sent the email. Have you read it yet?
= Tôi vừa gửi email. Bạn đọc chưa?
> They have already left.
= Họ đã đi rồi.

## Been và gone
> She has gone to London.
= Cô ấy đã đi London (và hiện vẫn ở đó hoặc đang trên đường).
> She has been to London.
= Cô ấy đã từng đến London (và đã trở về).

## Dấu hiệu nhận biết
- just, already, yet, ever, never, recently, lately, so far, up to now, until now, up to the present.
- for + khoảng thời gian, since + mốc thời gian, how long.
- this morning/week/month/year, today (khi khoảng thời gian chưa hết), several times, many times, the first time.

## Phân biệt với quá khứ đơn
- Quá khứ đơn: có thời điểm xác định, sự việc đã kết thúc, không còn liên hệ với hiện tại. Hiện tại hoàn thành: không nêu thời điểm, hoặc khoảng thời gian kéo dài đến nay.
> I have lost my phone. / I lost my phone yesterday.
= Tôi làm mất điện thoại rồi (hiện vẫn chưa tìm thấy). / Hôm qua tôi làm mất điện thoại (kể lại sự việc).
> He has worked here for five years. / He worked here for five years.
= Anh ấy làm ở đây được năm năm (vẫn đang làm). / Anh ấy từng làm ở đây năm năm (nay không làm nữa).

## Lỗi thường gặp
- Dùng với mốc thời gian quá khứ xác định. Sai: I have seen him yesterday. Đúng: I saw him yesterday.
- Nhầm for và since. Sai: since three years. Đúng: for three years.
- Dùng V2 thay cho V3. Sai: I have went. Đúng: I have gone.
- Dùng hiện tại đơn cho việc kéo dài đến nay. Sai: I live here since 2019. Đúng: I have lived here since 2019.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000003' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì hiện tại hoàn thành tiếp diễn (Present Perfect Continuous) diễn tả hành động bắt đầu trong quá khứ, diễn ra liên tục đến hiện tại (có thể vẫn đang tiếp tục) hoặc vừa mới dừng và còn để lại dấu vết. Thì này nhấn mạnh quá trình và khoảng thời gian, không nhấn mạnh kết quả.

## Cấu trúc
| (+) S + have/has + been + V-ing
| (−) S + have/has + not + been + V-ing
| (?) Have/Has + S + been + V-ing?
| How long + have/has + S + been + V-ing?
- I, you, we, they và chủ ngữ số nhiều dùng have; he, she, it và chủ ngữ số ít dùng has. Been luôn giữ nguyên.
> I have been waiting for you for 30 minutes.
= Tôi đã đợi bạn 30 phút rồi.
> She hasn't been sleeping well recently.
= Gần đây cô ấy ngủ không ngon.
> Have you been crying? – Yes, I have. / No, I haven't.
= Bạn vừa khóc à? – Ừ. / Không.
> How long have they been learning Korean?
= Họ học tiếng Hàn được bao lâu rồi?

## Cách dùng
1. Hành động bắt đầu trong quá khứ, kéo dài liên tục đến hiện tại và có thể còn tiếp diễn; nhấn mạnh độ dài thời gian.
> It has been raining since this morning.
= Trời mưa từ sáng đến giờ.
> We have been working on this project for six months.
= Chúng tôi làm dự án này được sáu tháng rồi.
2. Hành động vừa dừng lại nhưng kết quả còn nhìn thấy ở hiện tại.
> I'm tired because I have been running.
= Tôi mệt vì vừa chạy bộ.
> Your eyes are red. Have you been crying?
= Mắt bạn đỏ quá. Bạn vừa khóc à?
3. Hành động lặp lại nhiều lần trong một khoảng thời gian tính đến nay.
> She has been calling me all day.
= Cô ấy gọi cho tôi suốt cả ngày.
4. Thể hiện sự bực bội, nghi ngờ hay phàn nàn về việc đã kéo dài.
> Who has been using my laptop?
= Ai đã dùng laptop của tôi vậy?

## Dấu hiệu nhận biết
- for + khoảng thời gian, since + mốc thời gian, how long.
- all day, all morning, all week, the whole day, recently, lately, these days.

## Phân biệt với hiện tại hoàn thành
- Hoàn thành tiếp diễn nhấn mạnh quá trình, thời gian (làm bao lâu). Hiện tại hoàn thành nhấn mạnh kết quả, số lượng (làm được bao nhiêu, đã xong chưa).
> I have been writing emails all morning.
= Tôi viết email cả buổi sáng (nhấn mạnh quá trình).
> I have written ten emails this morning.
= Sáng nay tôi đã viết được mười email (nhấn mạnh kết quả, số lượng).
> She has been painting the room. / She has painted the room.
= Cô ấy vừa sơn phòng, có thể chưa xong (người còn dính sơn). / Cô ấy đã sơn xong căn phòng.
- Với live, work, teach, study, hai thì gần như cùng nghĩa: I have lived here / I have been living here for five years.
- Khi có số lượng hoặc số lần cụ thể thì dùng hiện tại hoàn thành, không dùng dạng tiếp diễn.

## Lưu ý
- Không dùng với động từ trạng thái (know, believe, own, like, want...): thay bằng hiện tại hoàn thành.
> I have known her for years.
= Tôi quen cô ấy nhiều năm rồi (không nói have been knowing).

## Lỗi thường gặp
- Thiếu been. Sai: I have waiting for an hour. Đúng: I have been waiting for an hour.
- Dùng với số lượng cụ thể. Sai: I have been reading three books. Đúng: I have read three books.
- Dùng hiện tại tiếp diễn với for/since. Sai: I am studying English for two years. Đúng: I have been studying English for two years.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000004' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì quá khứ đơn (Past Simple) diễn tả hành động, sự việc đã xảy ra và kết thúc hoàn toàn tại một thời điểm hoặc trong một khoảng thời gian xác định trong quá khứ, không còn liên hệ với hiện tại. Đây là thì chính để kể chuyện và thuật lại sự kiện.

## Cấu trúc với động từ thường
| (+) S + V2/ed + O
| (−) S + did + not + V-inf + O
| (?) Did + S + V-inf + O?
| Wh- + did + S + V-inf?
- Mọi ngôi đều dùng cùng một dạng động từ và cùng trợ động từ did.
- Sau did/didn't, động từ trở về nguyên mẫu: She didn't go (không viết didn't went).
> I watched a film last night.
= Tối qua tôi đã xem một bộ phim.
> They didn't come to the party.
= Họ đã không đến bữa tiệc.
> Did you see the news? – Yes, I did. / No, I didn't.
= Bạn có xem tin tức không? – Có. / Không.
> When did you buy this car?
= Bạn mua chiếc xe này khi nào?

## Cấu trúc với động từ to be
| (+) S + was/were + N/Adj
| (−) S + was/were + not + N/Adj
| (?) Was/Were + S + N/Adj?
- I, he, she, it và chủ ngữ số ít dùng was; you, we, they và chủ ngữ số nhiều dùng were. Rút gọn: wasn't, weren't.
> The weather was terrible yesterday.
= Hôm qua thời tiết rất tệ.
> Were you at home last night?
= Tối qua bạn có ở nhà không?

## Quy tắc thêm -ed
- Hầu hết động từ thêm -ed: work → worked, play → played.
- Tận cùng bằng e: chỉ thêm d: live → lived, agree → agreed.
- Phụ âm + y: đổi y thành i rồi thêm -ed: study → studied, cry → cried. Nguyên âm + y giữ nguyên: stay → stayed.
- Động từ một âm tiết tận cùng bằng phụ âm – nguyên âm – phụ âm: gấp đôi phụ âm cuối: stop → stopped, plan → planned. Hai âm tiết có trọng âm ở âm cuối cũng gấp đôi: prefer → preferred.
- Phát âm -ed: /ɪd/ sau /t/, /d/ (wanted, needed); /t/ sau các âm vô thanh /p, k, f, s, ʃ, tʃ/ (stopped, looked, washed, watched); /d/ trong các trường hợp còn lại (played, lived).
- Động từ bất quy tắc phải học thuộc cột 2: go → went, see → saw, buy → bought, eat → ate, take → took, have → had, make → made.

## Cách dùng
1. Hành động đã xảy ra và kết thúc tại một thời điểm xác định trong quá khứ.
> She graduated from university in 2019.
= Cô ấy tốt nghiệp đại học năm 2019.
2. Chuỗi hành động nối tiếp nhau trong quá khứ (kể chuyện).
> He came home, took a shower and went to bed.
= Anh ấy về nhà, tắm rồi đi ngủ.
3. Hành động kéo dài trong một khoảng thời gian đã kết thúc.
> My grandfather worked as a doctor for 30 years.
= Ông tôi làm bác sĩ suốt 30 năm (nay ông không còn làm).
4. Thói quen trong quá khứ nay không còn, thường kèm always, often hoặc dùng used to + V-inf.
> When I was a child, I often swam in the river.
= Hồi nhỏ tôi thường bơi ở sông.
> I used to smoke, but I quit two years ago.
= Tôi từng hút thuốc nhưng đã bỏ hai năm trước.
5. Hành động ngắn xen vào một hành động đang diễn ra trong quá khứ (hành động đang diễn ra chia quá khứ tiếp diễn).
> I was having dinner when she called.
= Tôi đang ăn tối thì cô ấy gọi.
6. Trong câu điều kiện loại 2, câu ước (wish) và It's time + S + V2 để nói điều không có thật hoặc chưa xảy ra ở hiện tại.
> If I had more time, I would learn French.
= Nếu có nhiều thời gian hơn, tôi sẽ học tiếng Pháp.
> I wish I knew the answer.
= Ước gì tôi biết câu trả lời.
> It's time we went home.
= Đã đến lúc chúng ta về nhà rồi.

## Dấu hiệu nhận biết
- yesterday, the day before yesterday, last night/week/month/year/summer.
- khoảng thời gian + ago: two days ago, a long time ago.
- in + năm hoặc mốc trong quá khứ (in 2010, in the past), when I was young, at that time, once upon a time.

## Phân biệt với hiện tại hoàn thành
> I saw that film last week. / I have seen that film.
= Tôi xem phim đó tuần trước (thời điểm xác định). / Tôi đã xem phim đó rồi (trải nghiệm, không nói khi nào).

## Lỗi thường gặp
- Dùng V2 sau did. Sai: Did you went? Đúng: Did you go?
- Thêm -ed cho động từ bất quy tắc. Sai: I buyed a book. Đúng: I bought a book.
- Dùng was/were với động từ thường. Sai: I was go to school. Đúng: I went to school.
- Nhầm used to và be used to. I used to get up early: trước đây tôi hay dậy sớm. I am used to getting up early: tôi đã quen với việc dậy sớm.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000005' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì quá khứ tiếp diễn (Past Continuous) diễn tả hành động đang diễn ra tại một thời điểm xác định trong quá khứ, hoặc đang diễn ra thì một hành động khác xen vào. Thì này thường dùng để dựng bối cảnh cho câu chuyện.

## Cấu trúc
| (+) S + was/were + V-ing
| (−) S + was/were + not + V-ing
| (?) Was/Were + S + V-ing?
| Wh- + was/were + S + V-ing?
- I, he, she, it và chủ ngữ số ít dùng was; you, we, they và chủ ngữ số nhiều dùng were.
> At 8 p.m. yesterday, I was doing my homework.
= Lúc 8 giờ tối qua, tôi đang làm bài tập.
> They weren't listening to the teacher.
= Họ đã không chú ý nghe thầy giáo.
> Were you sleeping when I called? – Yes, I was. / No, I wasn't.
= Lúc tôi gọi bạn đang ngủ à? – Ừ. / Không.
> What were you doing at this time last year?
= Vào giờ này năm ngoái bạn đang làm gì?

## Cách dùng
1. Hành động đang diễn ra tại một thời điểm cụ thể trong quá khứ.
> At 10 o'clock last night, we were watching a football match.
= Lúc 10 giờ tối qua, chúng tôi đang xem một trận bóng đá.
2. Hành động đang diễn ra thì một hành động khác xen vào. Hành động dài chia quá khứ tiếp diễn, hành động ngắn xen vào chia quá khứ đơn.
> I was walking home when it started to rain.
= Tôi đang đi bộ về nhà thì trời bắt đầu mưa.
> While she was cooking, the power went out.
= Trong lúc cô ấy đang nấu ăn thì mất điện.
3. Hai hay nhiều hành động diễn ra song song trong quá khứ (thường nối bằng while).
> While I was reading, my brother was playing the guitar.
= Trong khi tôi đang đọc sách thì em trai tôi đang chơi đàn ghi-ta.
4. Miêu tả bối cảnh, không khí cho câu chuyện.
> The sun was shining and the birds were singing.
= Mặt trời đang chiếu sáng và chim đang hót.
5. Phàn nàn về thói quen gây khó chịu trong quá khứ (với always, constantly).
> He was always complaining about his job.
= Anh ta lúc nào cũng than phiền về công việc.
6. Kế hoạch đã định trong quá khứ (tương lai nhìn từ quá khứ), hay gặp trong câu tường thuật.
> She said she was leaving the next day.
= Cô ấy nói hôm sau cô ấy sẽ đi.

## When và while
- when thường đi với hành động ngắn (quá khứ đơn); while thường đi với hành động kéo dài (quá khứ tiếp diễn).
- Hai hành động nối tiếp nhau thì cả hai chia quá khứ đơn.
> When she arrived, we started the meeting.
= Cô ấy đến rồi chúng tôi mới bắt đầu cuộc họp.
> When she arrived, we were having the meeting.
= Khi cô ấy đến, cuộc họp đang diễn ra.

## Dấu hiệu nhận biết
- at + giờ + thời gian quá khứ: at 7 p.m. yesterday, at this time last week, at that time, at that moment.
- when, while, as; all day yesterday, all morning, the whole evening.

## Lưu ý
- Không dùng với động từ trạng thái. Sai: I was knowing the answer. Đúng: I knew the answer.

## Lỗi thường gặp
- Đảo vai hai hành động. Sai: I watched TV when the phone was ringing. Đúng: I was watching TV when the phone rang.
- Dùng was với chủ ngữ số nhiều. Sai: They was playing. Đúng: They were playing.
- Dùng quá khứ tiếp diễn cho chuỗi hành động nối tiếp. Sai: He was getting up, was having breakfast and was leaving. Đúng: He got up, had breakfast and left.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000006' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì quá khứ hoàn thành (Past Perfect) diễn tả hành động đã xảy ra và hoàn tất trước một hành động khác hoặc trước một thời điểm trong quá khứ. Có thể hiểu đây là "quá khứ của quá khứ": thì này cho người nghe biết việc nào xảy ra trước.

## Cấu trúc
| (+) S + had + V3/ed
| (−) S + had + not + V3/ed
| (?) Had + S + V3/ed?
| Wh- + had + S + V3/ed?
- Mọi ngôi đều dùng had. Rút gọn: I'd, she'd, hadn't. I'd cũng có thể là I would, xem động từ đi sau: I'd gone = I had gone, I'd go = I would go.
> When we arrived, the film had already started.
= Khi chúng tôi đến, bộ phim đã bắt đầu rồi.
> I hadn't met him before the party.
= Trước bữa tiệc tôi chưa từng gặp anh ấy.
> Had you finished the report before the meeting? – Yes, I had. / No, I hadn't.
= Bạn đã làm xong báo cáo trước cuộc họp chưa? – Rồi. / Chưa.

## Cách dùng
1. Hành động xảy ra trước một hành động khác trong quá khứ: việc xảy ra trước chia quá khứ hoàn thành, việc xảy ra sau chia quá khứ đơn.
> She had left before I got there.
= Cô ấy đã rời đi trước khi tôi đến đó.
> After he had finished his work, he went home.
= Sau khi làm xong việc, anh ấy về nhà.
2. Hành động hoàn tất trước một mốc thời gian trong quá khứ.
> By 2010, they had built three factories.
= Đến năm 2010, họ đã xây được ba nhà máy.
3. Trải nghiệm hoặc trạng thái kéo dài đến một thời điểm trong quá khứ.
> It was the first time I had seen the sea.
= Đó là lần đầu tiên tôi nhìn thấy biển.
> They had been married for 20 years when they moved to Canada.
= Họ đã cưới nhau được 20 năm khi chuyển sang Canada.
4. Giải thích nguyên nhân của một tình huống trong quá khứ.
> He was upset because he had failed the exam.
= Anh ấy buồn vì đã thi trượt.
5. Câu điều kiện loại 3 và câu ước về điều trái với quá khứ.
> If I had studied harder, I would have passed the exam.
= Nếu tôi học chăm hơn thì tôi đã đỗ kỳ thi.
> I wish I had told her the truth.
= Ước gì tôi đã nói thật với cô ấy.
6. Câu tường thuật khi động từ tường thuật ở quá khứ (lùi thì từ quá khứ đơn hoặc hiện tại hoàn thành).
> She said that she had lost her passport.
= Cô ấy nói rằng cô ấy đã làm mất hộ chiếu.

## Cấu trúc hay gặp
| No sooner + had + S + V3 + than + S + V2
| Hardly/Scarcely + had + S + V3 + when + S + V2
- Hai cấu trúc trên cùng nghĩa "vừa mới ... thì ...", có đảo ngữ.
> No sooner had I arrived than it began to rain.
= Tôi vừa đến nơi thì trời bắt đầu mưa.
| S + had + V3 + before/by the time + S + V2
| S + V2 + after + S + had + V3

## Dấu hiệu nhận biết
- before, after, by the time, by + mốc quá khứ (by 2010, by the end of last year), until then, already, just, never ... before, when (khi một việc đã xong trước việc kia).

## Lưu ý
- Khi thứ tự đã rõ nhờ before hoặc after, có thể dùng quá khứ đơn cho cả hai vế: After he finished his work, he went home.
- Khi kể các việc theo đúng thứ tự xảy ra thì dùng quá khứ đơn; chỉ dùng quá khứ hoàn thành khi cần quay lui về việc xảy ra trước.
> When I got home, my wife cooked dinner.
= Tôi về nhà rồi vợ tôi mới nấu bữa tối.
> When I got home, my wife had cooked dinner.
= Khi tôi về nhà, vợ tôi đã nấu xong bữa tối.

## Lỗi thường gặp
- Dùng quá khứ hoàn thành cho việc xảy ra sau. Sai: I had gone out after I finished dinner. Đúng: I went out after I had finished dinner.
- Dùng khi không có mốc quá khứ nào để so sánh. Sai: I had visited Hue last year. Đúng: I visited Hue last year.
- Dùng V2 sau had. Sai: had went. Đúng: had gone.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000007' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì quá khứ hoàn thành tiếp diễn (Past Perfect Continuous) diễn tả hành động đã diễn ra liên tục trong một khoảng thời gian, kéo dài cho đến trước (hoặc đến đúng) một hành động hay thời điểm khác trong quá khứ. Thì này nhấn mạnh quá trình và độ dài, giống hiện tại hoàn thành tiếp diễn nhưng lùi mốc về quá khứ.

## Cấu trúc
| (+) S + had + been + V-ing
| (−) S + had + not + been + V-ing
| (?) Had + S + been + V-ing?
| How long + had + S + been + V-ing?
> They had been talking for an hour when the teacher came in.
= Họ đã nói chuyện được một tiếng thì cô giáo bước vào.
> She hadn't been feeling well for days before she saw a doctor.
= Cô ấy thấy không khỏe nhiều ngày trước khi đi khám bác sĩ.
> Had you been waiting long when the bus arrived? – Yes, I had. / No, I hadn't.
= Khi xe buýt đến bạn đã đợi lâu chưa? – Lâu rồi. / Chưa lâu.
> How long had he been working there before he was promoted?
= Anh ấy đã làm ở đó bao lâu trước khi được thăng chức?

## Cách dùng
1. Hành động kéo dài liên tục đến một thời điểm hoặc một hành động khác trong quá khứ; nhấn mạnh khoảng thời gian.
> I had been living in Hanoi for five years before I moved to Saigon.
= Tôi đã sống ở Hà Nội năm năm trước khi chuyển vào Sài Gòn.
> By the time the rescue team arrived, they had been waiting for ten hours.
= Đến lúc đội cứu hộ tới, họ đã chờ suốt mười tiếng.
2. Nguyên nhân của một kết quả nhìn thấy được trong quá khứ.
> The ground was wet because it had been raining all night.
= Mặt đất ướt vì trời đã mưa suốt đêm.
> He was exhausted because he had been working without a break.
= Anh ấy kiệt sức vì đã làm việc không nghỉ.
3. Câu tường thuật, lùi thì từ hiện tại hoàn thành tiếp diễn hoặc quá khứ tiếp diễn.
> She said she had been studying all day.
= Cô ấy nói cô ấy đã học cả ngày.
4. Câu điều kiện loại 3 dạng tiếp diễn, nhấn mạnh quá trình (ít gặp hơn).
> If I hadn't been driving so fast, I wouldn't have had the accident.
= Nếu tôi không lái xe nhanh như vậy thì đã không gặp tai nạn.

## Dấu hiệu nhận biết
- for + khoảng thời gian, since + mốc thời gian, kết hợp với before, by the time, when, until + mệnh đề quá khứ đơn.
- all day, all night, the whole morning (tính đến trước một sự việc trong quá khứ).

## Phân biệt với quá khứ hoàn thành
> She had been writing letters all afternoon.
= Cô ấy đã viết thư cả buổi chiều (nhấn mạnh quá trình).
> She had written five letters by 6 p.m.
= Đến 6 giờ chiều cô ấy đã viết xong năm lá thư (nhấn mạnh kết quả, số lượng).

## Lưu ý
- Không dùng với động từ trạng thái. Sai: I had been knowing him for years. Đúng: I had known him for years.
- Thường cần một mốc quá khứ khác trong câu hoặc trong ngữ cảnh làm điểm kết thúc.

## Lỗi thường gặp
- Thiếu been. Sai: I had waiting. Đúng: I had been waiting.
- Dùng với số lượng cụ thể. Sai: He had been drinking three cups. Đúng: He had drunk three cups.
- Dùng khi mốc kết thúc là hiện tại. Sai: I had been learning English for two years (tính đến nay). Đúng: I have been learning English for two years.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000008' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì tương lai đơn (Future Simple) với will diễn tả sự việc sẽ xảy ra trong tương lai mà không có kế hoạch từ trước: quyết định ngay lúc nói, dự đoán theo ý kiến chủ quan, lời hứa, lời đề nghị, lời yêu cầu. Cần phân biệt will với be going to và với hiện tại tiếp diễn khi nói về tương lai.

## Cấu trúc
| (+) S + will + V-inf
| (−) S + will not (won't) + V-inf
| (?) Will + S + V-inf?
| Wh- + will + S + V-inf?
- Mọi ngôi đều dùng will + động từ nguyên mẫu không to. Rút gọn: I'll, she'll, won't.
- Shall dùng với I/we trong câu hỏi để đề nghị, gợi ý: Shall I open the window? Shall we go?
> I will help you with your homework.
= Tôi sẽ giúp bạn làm bài tập.
> It won't take long.
= Việc này sẽ không mất nhiều thời gian đâu.
> Will you come to my party? – Yes, I will. / No, I won't.
= Bạn sẽ đến bữa tiệc của tôi chứ? – Có. / Không.
> What will you do after graduation?
= Bạn sẽ làm gì sau khi tốt nghiệp?

## Cách dùng
1. Quyết định đưa ra ngay tại thời điểm nói, không có kế hoạch từ trước.
> The phone is ringing. I'll answer it.
= Điện thoại reo kìa. Để tôi nghe.
> I'm thirsty. I think I'll have some water.
= Tôi khát quá. Chắc tôi sẽ uống chút nước.
2. Dự đoán dựa trên ý kiến, niềm tin, kinh nghiệm cá nhân (thường với I think, I believe, I'm sure, probably, perhaps).
> I think it will rain tomorrow.
= Tôi nghĩ mai trời sẽ mưa.
> She will probably pass the exam.
= Có lẽ cô ấy sẽ đỗ kỳ thi.
3. Lời hứa, lời đe dọa, lời cảnh báo.
> I promise I won't tell anyone.
= Tôi hứa sẽ không nói với ai.
> Be careful or you'll fall.
= Cẩn thận kẻo ngã.
4. Lời đề nghị giúp đỡ, lời yêu cầu, lời mời.
> I'll carry your bag for you.
= Để tôi xách túi giúp bạn.
> Will you close the door, please?
= Bạn đóng cửa giúp tôi được không?
5. Sự việc chắc chắn sẽ xảy ra trong tương lai.
> Next year I will be 30.
= Năm sau tôi sẽ 30 tuổi.
6. Mệnh đề chính của câu điều kiện loại 1.
> If you study hard, you will pass the exam.
= Nếu bạn học chăm, bạn sẽ đỗ kỳ thi.

## Will và be going to
| S + am/is/are + going to + V-inf
- be going to: kế hoạch, ý định đã có từ trước; dự đoán dựa trên dấu hiệu, bằng chứng ở hiện tại.
- will: quyết định tức thời; dự đoán theo ý kiến chủ quan.
> I'm going to visit my grandparents this weekend.
= Cuối tuần này tôi định về thăm ông bà (đã lên kế hoạch).
> Look at those dark clouds! It's going to rain.
= Nhìn đám mây đen kìa! Trời sắp mưa rồi (có dấu hiệu).
> We've run out of milk. – Oh, I'll buy some.
= Hết sữa rồi. – Ồ, để tôi đi mua (vừa quyết định).

## Các cách nói về tương lai khác
- Hiện tại tiếp diễn: sự sắp xếp đã chốt (I'm meeting Lan at 7).
- Hiện tại đơn: lịch trình, thời gian biểu (The train leaves at 6).
- be about to + V-inf: sắp sửa xảy ra ngay (The film is about to start).

## Dấu hiệu nhận biết
- tomorrow, next week/month/year, in + khoảng thời gian (in two days), soon, in the future, someday.
- I think, I believe, I'm sure, I promise, I hope, probably, perhaps, maybe.

## Lưu ý quan trọng
- Không dùng will trong mệnh đề thời gian (when, as soon as, before, after, until) và trong mệnh đề if; dùng hiện tại đơn.
> I will call you as soon as I get home.
= Tôi sẽ gọi cho bạn ngay khi về đến nhà (không nói as soon as I will get home).

## Lỗi thường gặp
- Chia động từ sau will. Sai: She will goes. Đúng: She will go.
- Thêm to sau will. Sai: I will to help you. Đúng: I will help you.
- Dùng will cho kế hoạch đã định. Sai: I will fly to Hue tomorrow, I booked the ticket last week. Đúng: I'm flying (I'm going to fly) to Hue tomorrow.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000009' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì tương lai tiếp diễn (Future Continuous) diễn tả hành động sẽ đang diễn ra tại một thời điểm xác định hoặc trong một khoảng thời gian trong tương lai. Có thể hình dung thì này như việc "chụp" lại một khoảnh khắc trong tương lai khi hành động đang dở dang.

## Cấu trúc
| (+) S + will + be + V-ing
| (−) S + will not (won't) + be + V-ing
| (?) Will + S + be + V-ing?
| Wh- + will + S + be + V-ing?
> This time next week, I will be lying on the beach.
= Giờ này tuần sau, tôi sẽ đang nằm trên bãi biển.
> Don't call me at 9; I won't be working then.
= Đừng gọi tôi lúc 9 giờ, lúc đó tôi sẽ không làm việc.
> Will you be using the car tonight? – Yes, I will. / No, I won't.
= Tối nay bạn có dùng xe không? – Có. / Không.
> What will you be doing at 8 p.m. tomorrow?
= 8 giờ tối mai bạn sẽ đang làm gì?

## Cách dùng
1. Hành động sẽ đang diễn ra tại một thời điểm xác định trong tương lai.
> At 10 a.m. tomorrow, she will be taking her driving test.
= Vào 10 giờ sáng mai, cô ấy sẽ đang thi bằng lái.
2. Hành động sẽ đang diễn ra thì một hành động khác xen vào (hành động xen vào chia hiện tại đơn).
> When you arrive, I will be waiting at the gate.
= Khi bạn đến, tôi sẽ đang đợi ở cổng.
3. Hành động kéo dài suốt một khoảng thời gian trong tương lai.
> I will be working on this report all day tomorrow.
= Ngày mai tôi sẽ làm bản báo cáo này cả ngày.
4. Sự việc sẽ diễn ra như một phần của lịch trình, kế hoạch thông thường (không phải ý định riêng).
> I will be seeing John at the conference anyway, so I can give him the file.
= Đằng nào tôi cũng sẽ gặp John ở hội nghị, nên tôi có thể đưa tài liệu cho anh ấy.
5. Hỏi lịch sự về kế hoạch của người khác, nhất là khi muốn nhờ việc.
> Will you be passing the post office? Could you post this letter for me?
= Bạn có đi ngang bưu điện không? Bạn gửi giúp tôi lá thư này được chứ?
6. Suy đoán về việc có lẽ đang diễn ra ở hiện tại.
> Don't call her now; she will be sleeping.
= Đừng gọi cô ấy lúc này, chắc cô ấy đang ngủ.

## Dấu hiệu nhận biết
- at this time/at this moment + thời gian tương lai: at this time tomorrow, this time next week.
- at + giờ + thời gian tương lai: at 9 a.m. next Monday.
- when + mệnh đề hiện tại đơn; all day tomorrow, the whole of next week.

## Phân biệt với tương lai đơn
> I will cook dinner at 7.
= Tôi sẽ nấu bữa tối lúc 7 giờ (bắt đầu nấu lúc 7 giờ).
> I will be cooking dinner at 7.
= Lúc 7 giờ tôi sẽ đang nấu bữa tối (đã bắt đầu trước 7 giờ và đang dở).

## Lưu ý
- Không dùng với động từ trạng thái. Sai: I will be knowing. Đúng: I will know.
- Mệnh đề thời gian không dùng will be V-ing mà dùng hiện tại tiếp diễn: While I am travelling, ... (không nói While I will be travelling).

## Lỗi thường gặp
- Thiếu be. Sai: I will working. Đúng: I will be working.
- Chia be theo ngôi. Sai: She will is working. Đúng: She will be working.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000010' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì tương lai hoàn thành (Future Perfect) diễn tả hành động sẽ hoàn tất trước một thời điểm hoặc trước một hành động khác trong tương lai. Người nói đứng ở một mốc tương lai và nhìn lại việc đã xong.

## Cấu trúc
| (+) S + will + have + V3/ed
| (−) S + will not (won't) + have + V3/ed
| (?) Will + S + have + V3/ed?
| Wh- + will + S + have + V3/ed?
- Mọi ngôi đều dùng have, không dùng has sau will.
> By next month, I will have saved enough money to buy a laptop.
= Đến tháng sau, tôi sẽ để dành đủ tiền mua máy tính xách tay.
> They won't have finished the work by Friday.
= Họ sẽ không xong việc trước thứ Sáu đâu.
> Will you have read the report before the meeting? – Yes, I will. / No, I won't.
= Bạn sẽ đọc xong báo cáo trước cuộc họp chứ? – Có. / Không.
> How many books will you have read by the end of the year?
= Đến cuối năm bạn sẽ đọc được bao nhiêu cuốn sách?

## Cách dùng
1. Hành động sẽ hoàn tất trước một mốc thời gian trong tương lai.
> By 2030, the company will have opened 50 stores.
= Đến năm 2030, công ty sẽ mở được 50 cửa hàng.
2. Hành động sẽ hoàn tất trước một hành động khác trong tương lai (hành động sau chia hiện tại đơn).
> By the time you arrive, we will have eaten dinner.
= Trước khi bạn đến, chúng tôi sẽ ăn tối xong.
> The train will have left before we get to the station.
= Tàu sẽ chạy mất trước khi chúng ta đến ga.
3. Thời gian hoặc trạng thái kéo dài tính đến một mốc tương lai, nhất là với động từ trạng thái.
> Next month, we will have known each other for ten years.
= Đến tháng sau, chúng tôi sẽ quen nhau được mười năm.
4. Suy đoán về việc có lẽ đã xảy ra.
> It's 9 p.m.; they will have arrived home by now.
= 9 giờ tối rồi, chắc giờ họ đã về đến nhà.

## Dấu hiệu nhận biết
- by + mốc thời gian tương lai: by tomorrow, by 5 p.m., by next week, by the end of this month/year.
- by the time + mệnh đề hiện tại đơn; before + mốc hoặc mệnh đề tương lai; in + khoảng thời gian (in two years' time).

## Phân biệt với tương lai đơn
> I will finish the report tomorrow.
= Ngày mai tôi sẽ làm xong báo cáo (việc diễn ra vào ngày mai).
> I will have finished the report by tomorrow.
= Trước ngày mai tôi sẽ làm xong báo cáo (đến mai thì việc đã xong).

## Lưu ý
- Trong mệnh đề by the time, before, when chỉ tương lai, dùng hiện tại đơn hoặc hiện tại hoàn thành, không dùng will have.
> I will call you when I have finished.
= Tôi sẽ gọi cho bạn khi tôi làm xong.

## Lỗi thường gặp
- Dùng has sau will. Sai: She will has finished. Đúng: She will have finished.
- Dùng V2 thay cho V3. Sai: will have went. Đúng: will have gone.
- Dùng will trong mệnh đề by the time. Sai: By the time you will arrive. Đúng: By the time you arrive.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000011' and kind = 'TENSE';

update grammar_topic set details = btrim(replace($lesson$
## Định nghĩa
Thì tương lai hoàn thành tiếp diễn (Future Perfect Continuous) diễn tả hành động đã bắt đầu từ trước và sẽ diễn ra liên tục cho đến một thời điểm trong tương lai, nhấn mạnh tổng độ dài thời gian tính đến mốc đó. Đây là thì ít dùng nhất trong giao tiếp hằng ngày, thường xuất hiện khi muốn nhấn mạnh "đến lúc đó sẽ được bao lâu".

## Cấu trúc
| (+) S + will + have + been + V-ing
| (−) S + will not (won't) + have + been + V-ing
| (?) Will + S + have + been + V-ing?
| How long + will + S + have + been + V-ing?
> By December, I will have been working here for five years.
= Đến tháng Mười Hai, tôi sẽ làm việc ở đây được năm năm.
> She won't have been studying long enough to take the test.
= Cô ấy sẽ chưa học đủ lâu để đi thi.
> Will you have been living here for a year by next month? – Yes, I will. / No, I won't.
= Đến tháng sau bạn sẽ sống ở đây được một năm phải không? – Đúng vậy. / Không.
> How long will you have been learning English by the time you graduate?
= Đến lúc tốt nghiệp, bạn sẽ học tiếng Anh được bao lâu?

## Cách dùng
1. Hành động kéo dài liên tục đến một thời điểm trong tương lai; nhấn mạnh độ dài, thường có for + khoảng thời gian.
> By 2030, he will have been teaching for twenty years.
= Đến năm 2030, ông ấy sẽ dạy học được hai mươi năm.
2. Hành động kéo dài đến trước một hành động khác trong tương lai (hành động sau chia hiện tại đơn).
> When she gets her degree, she will have been studying at this university for six years.
= Khi nhận bằng, cô ấy sẽ học ở trường đại học này được sáu năm.
3. Giải thích nguyên nhân của một tình trạng trong tương lai.
> He will be tired when he arrives because he will have been driving all night.
= Anh ấy sẽ mệt khi đến nơi vì sẽ lái xe suốt đêm.

## Dấu hiệu nhận biết
- by + mốc tương lai kết hợp for + khoảng thời gian: by next year ... for 10 years.
- by the time + mệnh đề hiện tại đơn; when + mệnh đề hiện tại đơn.

## Phân biệt với tương lai hoàn thành
> By noon, I will have been cleaning for three hours.
= Đến trưa, tôi sẽ dọn dẹp được ba tiếng (nhấn mạnh quá trình, có thể còn dọn tiếp).
> By noon, I will have cleaned the whole house.
= Đến trưa, tôi sẽ dọn xong cả căn nhà (nhấn mạnh kết quả).

## Lưu ý
- Không dùng với động từ trạng thái. Sai: By June, I will have been knowing her for a year. Đúng: By June, I will have known her for a year.
- Trong giao tiếp, người bản xứ hay thay bằng cách nói đơn giản hơn.
> In June it will be five years since I started working here.
= Đến tháng Sáu là tròn năm năm kể từ khi tôi bắt đầu làm ở đây.

## Lỗi thường gặp
- Thiếu been hoặc have. Sai: I will have working / I will been working. Đúng: I will have been working.
- Thiếu khoảng thời gian làm câu mất ý nghĩa. Nên nói rõ for + khoảng thời gian.
$lesson$, chr(13), ''), chr(10)), updated_at = now()
where id = '00000000-0000-4000-a000-000000000012' and kind = 'TENSE';
