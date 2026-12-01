package vn.rikkei.cinemabox.showtime;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    long countByRoomId(Long roomId);

    /**
     * Đọc suất chiếu và KHOÁ dòng đó (SELECT ... FOR UPDATE) cho tới khi transaction kết thúc.
     * Các lượt đặt/huỷ vé cùng suất chiếu phải xếp hàng, nên số ghế đọc ra luôn là số mới nhất.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Showtime s where s.id = :id")
    Optional<Showtime> findByIdForUpdate(@Param("id") Long id);
}
