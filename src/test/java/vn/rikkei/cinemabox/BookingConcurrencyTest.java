package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static vn.rikkei.cinemabox.TestDataSupport.KHACH_STANDARD;
import static vn.rikkei.cinemabox.TestDataSupport.bodyDatVe;
import static vn.rikkei.cinemabox.TestDataSupport.soGheCon;
import static vn.rikkei.cinemabox.TestDataSupport.soVe;
import static vn.rikkei.cinemabox.TestDataSupport.taoSuatChieu;
import static vn.rikkei.cinemabox.TestDataSupport.tongVeXacNhan;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Test đồng thời: nhiều luồng cùng đặt vé một suất chiếu. Không dùng @Transactional trên test
 * vì mỗi request phải chạy transaction thật, riêng biệt, như khi nhiều người dùng gọi API.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    /** Chạy {@code soLuong} request đặt vé cùng lúc; trả về danh sách mã HTTP. */
    private List<Integer> chayDongThoi(int soLuong, long suat, int veMoiLan) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(soLuong);
        CountDownLatch sanSang = new CountDownLatch(soLuong);
        CountDownLatch xuatPhat = new CountDownLatch(1);
        List<Future<Integer>> ketQua = new ArrayList<>();
        try {
            for (int i = 0; i < soLuong; i++) {
                ketQua.add(pool.submit(() -> {
                    sanSang.countDown();
                    xuatPhat.await();
                    return mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                                    .content(bodyDatVe(KHACH_STANDARD, suat, veMoiLan)))
                            .andReturn().getResponse().getStatus();
                }));
            }
            sanSang.await(10, TimeUnit.SECONDS);
            xuatPhat.countDown();
            List<Integer> maHttp = new ArrayList<>();
            for (Future<Integer> f : ketQua) {
                maHttp.add(f.get(60, TimeUnit.SECONDS));
            }
            return maHttp;
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * 30 người cùng đặt 1 vé của suất chỉ còn 10 ghế: đúng 10 người thành công (201), 20 người bị
     * từ chối (409), ghế về đúng 0 (không âm), tổng vé CONFIRMED đúng 10.
     */
    @Test
    void ganDayGheThiKhongBanVuot() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 10);

        List<Integer> maHttp = chayDongThoi(30, suat, 1);

        long thanhCong = maHttp.stream().filter(c -> c == 201).count();
        long hetCho = maHttp.stream().filter(c -> c == 409).count();
        assertEquals(10, thanhCong, "Số lượt đặt thành công");
        assertEquals(20, hetCho, "Số lượt bị từ chối vì hết ghế");
        assertEquals(0, soGheCon(jdbc, suat), "Ghế còn lại phải đúng bằng 0");
        assertEquals(10, soVe(jdbc, suat), "Số vé đã lưu");
        assertEquals(10, tongVeXacNhan(jdbc, suat), "Tổng số ghế đã bán");
    }

    /** Mỗi người đặt 2 vé, 5 ghế: chỉ được 2 người (4 ghế), còn 1 ghế, không ai đặt lẻ vượt quá. */
    @Test
    void datNhieuVeMoiLanKhongBaoGioVuotSoGhe() throws Exception {
        long suat = taoSuatChieu(jdbc, 50_000, 5);

        List<Integer> maHttp = chayDongThoi(12, suat, 2);

        assertEquals(2, maHttp.stream().filter(c -> c == 201).count());
        assertEquals(10, maHttp.stream().filter(c -> c == 409).count());
        assertEquals(1, soGheCon(jdbc, suat));
        assertEquals(4, tongVeXacNhan(jdbc, suat));
    }

    /** Tất cả thanh toán đều lỗi: dù chạy đồng thời, ghế vẫn nguyên và không có vé nào được lưu. */
    @Test
    void thanhToanLoiDongThoiVanHoanTacHet() throws Exception {
        long suat = taoSuatChieu(jdbc, 600_000, 10);

        // 2 x 600.000 = 1.200.000 > hạn mức 1.000.000 -> cổng thanh toán từ chối tất cả
        List<Integer> maHttp = chayDongThoi(8, suat, 2);

        assertEquals(8, maHttp.stream().filter(c -> c == 402).count());
        assertEquals(10, soGheCon(jdbc, suat));
        assertEquals(0, soVe(jdbc, suat));
    }
}
