package vn.rikkei.cinemabox;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/**
 * Hàm dùng chung cho các test đặt vé. Mỗi test tự tạo suất chiếu riêng (không đụng dữ liệu mẫu)
 * nên các test không ảnh hưởng nhau và chạy theo thứ tự nào cũng được.
 */
final class TestDataSupport {

    /** Khách STANDARD trong dữ liệu mẫu (Trần Thị Bình). */
    static final long KHACH_STANDARD = 2L;
    /** Khách GOLD trong dữ liệu mẫu (Nguyễn Văn An). */
    static final long KHACH_GOLD = 1L;

    private TestDataSupport() {
    }

    static long taoSuatChieu(JdbcTemplate jdbc, long gia, int soGhe) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "insert into showtimes (movie_id, room_id, start_time, price, available_seats) values (?, ?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setLong(1, 1L);
            ps.setLong(2, 1L);
            ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.of(2027, 1, 1, 19, 0)));
            ps.setLong(4, gia);
            ps.setInt(5, soGhe);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    static int soGheCon(JdbcTemplate jdbc, long suatChieuId) {
        return jdbc.queryForObject("select available_seats from showtimes where id = ?", Integer.class, suatChieuId);
    }

    static int soVe(JdbcTemplate jdbc, long suatChieuId) {
        return jdbc.queryForObject("select count(*) from bookings where showtime_id = ?", Integer.class, suatChieuId);
    }

    static int tongVeXacNhan(JdbcTemplate jdbc, long suatChieuId) {
        return jdbc.queryForObject(
                "select coalesce(sum(quantity), 0) from bookings where showtime_id = ? and status = 'CONFIRMED'",
                Integer.class, suatChieuId);
    }

    static String bodyDatVe(long khachId, long suatChieuId, int soLuong) {
        return "{\"customerId\":" + khachId + ",\"showtimeId\":" + suatChieuId + ",\"quantity\":" + soLuong + "}";
    }
}
