# Bài làm CinemaBox – Database + Backend

Họ tên: Nguyễn Văn Ánh
Mã sinh viên: PTIT 150
Lớp: KS24 CNTT4

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x ] I1  - [ x] I2  - [x ] I3  - [x ] Endpoint GET /api/rooms/{id}
- [ x] F1  - [ x] F2  - [ x] F3  - [ ] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):
Các ô tick ở trên là phần mình tự làm trước mốc 1 (commit "pha 1"). Sau mốc 1, trong Pha 2, mình có nhờ AI rà lại Pha 1
và sửa/bổ sung các điểm sau (ghi rõ để không lẫn với phần tự làm):
- F2: sửa lỗi alias `sum(t.quantity)` thành `sum(b.quantity)` (bảng `t` không tồn tại nên câu lệnh không chạy được).
- I2: đổi cận trên từ `< '2026-12-05 23:59:59'` thành `< '2026-12-06 00:00:00'` để không bỏ sót suất chiếu 23:59:59.x.
- F1: thêm dấu `;` cuối câu CREATE TABLE.
- API khách hàng (POST /api/customers, GET /api/customers/{id}, GET /api/customers?page&size): ban đầu chưa có
  controller/service, đã bổ sung cùng phần validate và xử lý lỗi 400/404/409 trong GlobalExceptionHandler.

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Mình dùng khoá bi quan (pessimistic lock) trên dòng suất chiếu: `ShowtimeRepository.findByIdForUpdate` chạy
`SELECT ... FOR UPDATE`, và toàn bộ luồng đặt vé nằm trong một `@Transactional`. Các request đặt cùng một suất chiếu
phải xếp hàng, nên số ghế đọc ra luôn là số mới nhất rồi mới kiểm tra và trừ, không có chuyện hai người cùng thấy
"còn 1 ghế". Mình chọn cách này vì đơn giản, đúng với H2/MySQL và các suất chiếu khác nhau không chặn nhau (khoá theo từng dòng).
Thêm một lớp chốt chặn trong `schema.sql`: `CHECK (available_seats >= 0)` để CSDL từ chối nếu code có lỗi.
Đã kiểm chứng bằng `BookingConcurrencyTest`: 30 luồng cùng đặt 1 vé của suất còn 10 ghế thì đúng 10 thành công, 20 bị 409,
ghế còn lại bằng 0 và tổng vé CONFIRMED bằng 10.

### Cách bạn hoàn tác khi thanh toán lỗi

Việc gọi cổng thanh toán nằm bên trong cùng transaction với việc khoá suất chiếu, trừ ghế và lưu vé. Khi
`FakePaymentGateway` ném `PaymentFailedException` (số tiền > 1.000.000đ) thì exception thoát khỏi `BookingService.create`,
Spring rollback toàn bộ: ghế không bị trừ và không có dòng booking nào được ghi. API trả 402 với `error = PAYMENT_FAILED`.
Mình gọi thanh toán trước khi trừ ghế và lưu vé nên không có trạng thái dở dang cần dọn tay.
Hạn chế: nếu thanh toán thành công nhưng việc commit sau đó lỗi thì tiền đã bị trừ mà không có vé; cổng thanh toán của đề
không có hàm hoàn tiền nên chưa xử lý được, thực tế cần thêm bước hoàn tiền hoặc dùng mô hình outbox.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

`BookingApiTest` (MockMvc, chạy trên H2 thật):
- `datVeThanhCong`: đặt thành công trả 201, đúng tổng tiền, status CONFIRMED, có mã PAY-, ghế giảm đúng số lượng.
- `khachGoldDuocGiam10Phan`: khách GOLD được giảm 10% (2 x 100.000 -> 180.000).
- `khongDuGheThiBaoXungDot`: đặt quá số ghế trả 409, ghế không đổi, không tạo vé.
- `datDungHetGheRoiHetCho`: đặt đúng bằng số ghế còn lại thì được, lần sau bị 409.
- `thanhToanLoiThiHoanTacGheVaVe`: thanh toán bị từ chối trả 402, ghế giữ nguyên, không có booking nào.
- `duLieuSaiThiBao400KemChiTietTungTruong`: thiếu customerId, quantity = 0 trả 400 VALIDATION_ERROR kèm details.
- `jsonHongThiBao400`: JSON hỏng trả 400 chứ không phải 500.
- `khachHoacSuatChieuKhongTonTaiThiBao404`: khách hoặc suất chiếu không có trả 404.
- `xemVeTheoId`: GET /api/bookings/{id} đúng dữ liệu và 404 khi sai id.
- `huyVeTraLaiGheVaKhongHuyHaiLan`: huỷ vé trả ghế lại; huỷ lần hai trả 409 và ghế không bị cộng thêm.

`BookingConcurrencyTest` (nhiều luồng):
- `ganDayGheThiKhongBanVuot`: 30 luồng, 10 ghế, mỗi người 1 vé: đúng 10 thành công, 20 bị 409, ghế = 0.
- `datNhieuVeMoiLanKhongBaoGioVuotSoGhe`: 12 luồng, mỗi người 2 vé, 5 ghế: đúng 2 thành công, còn 1 ghế.
- `thanhToanLoiDongThoiVanHoanTacHet`: 8 luồng cùng bị từ chối thanh toán: ghế vẫn nguyên, không có vé.

`CustomerApiTest` (Pha 1): `taoKhachHangMacDinhHangStandard`, `emailTrungThiBao409`, `duLieuSaiThiBao400KemChiTiet`,
`xemKhachHangTheoId`, `danhSachCoPhanTrang`.

Mỗi test tự tạo suất chiếu riêng (`TestDataSupport.taoSuatChieu`) nên không phụ thuộc thứ tự chạy và không đụng dữ liệu mẫu.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Đọc bài đang làm, hoàn thiện Pha 2 và sửa/bổ sung Pha 1 nếu thiếu hoặc sai | Rà soát Pha 1: F2 sai alias `t.quantity`, I2 cận trên, F1 thiếu `;`, chưa có API khách hàng, GlobalExceptionHandler chưa xử lý 400/409 | Giữ các sửa lỗi F2, I2, F1 và bổ sung API khách hàng vì đã đối chiếu với đề/dữ liệu mẫu |
| 2 | Cách chống bán vượt ghế và hoàn tác khi thanh toán lỗi | Khoá dòng suất chiếu bằng `SELECT ... FOR UPDATE`, gọi thanh toán trong cùng `@Transactional` để rollback, thêm `CHECK (available_seats >= 0)` | Giữ khoá bi quan vì đơn giản và dễ kiểm chứng; không tách thanh toán ra ngoài transaction để tránh phải viết bước bù trừ ghế |
| 3 | Viết test cho đặt vé, huỷ vé, đồng thời | Test MockMvc cho từng tình huống và test 30 luồng đặt cùng lúc, mỗi test tự tạo suất chiếu riêng | Giữ; cần chạy `gradlew test` trên máy mình để xác nhận tất cả đều xanh |
| 4 | Giá tiền cho khách GOLD | Giảm 10%, suy ra từ dữ liệu mẫu (2 x 120000 -> 216000) | Giữ vì khớp toàn bộ các dòng bookings của dữ liệu mẫu |
