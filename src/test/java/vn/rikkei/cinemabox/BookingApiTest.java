package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.rikkei.cinemabox.TestDataSupport.KHACH_GOLD;
import static vn.rikkei.cinemabox.TestDataSupport.KHACH_STANDARD;
import static vn.rikkei.cinemabox.TestDataSupport.bodyDatVe;
import static vn.rikkei.cinemabox.TestDataSupport.soGheCon;
import static vn.rikkei.cinemabox.TestDataSupport.soVe;
import static vn.rikkei.cinemabox.TestDataSupport.taoSuatChieu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Test API đặt vé (POST /api/bookings), huỷ vé và các trường hợp lỗi. */
@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    /** Khách STANDARD đặt 2 vé giá 100.000: 201, tổng 200.000, CONFIRMED, có mã PAY-, ghế giảm 2. */
    @Test
    void datVeThanhCong() throws Exception {
        long suat = taoSuatChieu(jdbc, 100_000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(KHACH_STANDARD))
                .andExpect(jsonPath("$.showtimeId").value(suat))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(200_000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef", startsWith("PAY-")));

        assertEquals(8, soGheCon(jdbc, suat));
        assertEquals(1, soVe(jdbc, suat));
    }

    /** Khách GOLD được giảm 10%: 2 x 100.000 -> 180.000. */
    @Test
    void khachGoldDuocGiam10Phan() throws Exception {
        long suat = taoSuatChieu(jdbc, 100_000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_GOLD, suat, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(180_000));
    }

    /** Đặt nhiều hơn số ghế còn lại: 409, ghế giữ nguyên, không tạo vé. */
    @Test
    void khongDuGheThiBaoXungDot() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 3);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 4)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.path").value("/api/bookings"));

        assertEquals(3, soGheCon(jdbc, suat));
        assertEquals(0, soVe(jdbc, suat));
    }

    /** Có thể đặt đúng bằng số ghế còn lại; lần đặt tiếp theo bị từ chối. */
    @Test
    void datDungHetGheRoiHetCho() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 2);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 2)))
                .andExpect(status().isCreated());
        assertEquals(0, soGheCon(jdbc, suat));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 1)))
                .andExpect(status().isConflict());
        assertEquals(0, soGheCon(jdbc, suat));
    }

    /**
     * Thanh toán lỗi (6 x 250.000 = 1.500.000 > hạn mức 1.000.000): trả 402 PAYMENT_FAILED
     * và HOÀN TÁC hoàn toàn: ghế không đổi, không có dòng booking nào.
     */
    @Test
    void thanhToanLoiThiHoanTacGheVaVe() throws Exception {
        long suat = taoSuatChieu(jdbc, 250_000, 10);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 6)))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertEquals(10, soGheCon(jdbc, suat));
        assertEquals(0, soVe(jdbc, suat));
    }

    /** Dữ liệu sai: quantity = 0 và thiếu customerId -> 400 VALIDATION_ERROR, details nêu từng trường. */
    @Test
    void duLieuSaiThiBao400KemChiTietTungTruong() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"showtimeId\":1,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details", hasSize(2)))
                .andExpect(jsonPath("$.details[0].field").value("customerId"))
                .andExpect(jsonPath("$.details[1].field").value("quantity"));
    }

    /** JSON hỏng -> 400, không phải 500. */
    @Test
    void jsonHongThiBao400() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{khong phai json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    /** Khách hoặc suất chiếu không tồn tại -> 404 và không đổi gì. */
    @Test
    void khachHoacSuatChieuKhongTonTaiThiBao404() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 5);

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(99_999, suat, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, 99_999, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        assertEquals(5, soGheCon(jdbc, suat));
    }

    /** Xem lại vé vừa đặt: GET /api/bookings/{id}; id không có -> 404. */
    @Test
    void xemVeTheoId() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 5);
        MvcResult r = mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 1)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = r.getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(get("/api/bookings/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(get("/api/bookings/999999")).andExpect(status().isNotFound());
    }

    /** Huỷ vé: trạng thái CANCELLED, ghế được trả lại; huỷ lần hai -> 409 và ghế không bị cộng thêm. */
    @Test
    void huyVeTraLaiGheVaKhongHuyHaiLan() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 5);
        MvcResult r = mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDatVe(KHACH_STANDARD, suat, 3)))
                .andExpect(status().isCreated())
                .andReturn();
        long id = Long.parseLong(r.getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1"));
        assertEquals(2, soGheCon(jdbc, suat));

        mvc.perform(post("/api/bookings/" + id + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(5, soGheCon(jdbc, suat));

        mvc.perform(post("/api/bookings/" + id + "/cancel"))
                .andExpect(status().isConflict());
        assertEquals(5, soGheCon(jdbc, suat));

        mvc.perform(post("/api/bookings/999999/cancel")).andExpect(status().isNotFound());
    }
}
