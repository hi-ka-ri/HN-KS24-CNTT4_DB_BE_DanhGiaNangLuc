package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ConflictException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@Service
@Transactional(readOnly = true)
public class BookingService {

    public static final String CONFIRMED = "CONFIRMED";
    public static final String CANCELLED = "CANCELLED";

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingRepository bookingRepository,
                          CustomerRepository customerRepository,
                          ShowtimeRepository showtimeRepository,
                          PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.paymentGateway = paymentGateway;
    }

    /**
     * Đặt vé. Toàn bộ các bước nằm trong MỘT transaction:
     * <ol>
     *   <li>khoá dòng suất chiếu (FOR UPDATE) -> các lượt đặt cùng suất chiếu xếp hàng;</li>
     *   <li>kiểm tra còn đủ ghế (đọc sau khi đã khoá nên không bao giờ đọc số cũ);</li>
     *   <li>tính tiền (khách GOLD giảm 10%) rồi gọi cổng thanh toán;</li>
     *   <li>trừ ghế, lưu vé CONFIRMED.</li>
     * </ol>
     * Nếu cổng thanh toán ném PaymentFailedException (RuntimeException), Spring rollback cả transaction:
     * ghế không bị trừ, không có dòng booking nào được ghi.
     */
    @Transactional
    public BookingResponse create(BookingRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + req.customerId()));
        Showtime showtime = showtimeRepository.findByIdForUpdate(req.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + req.showtimeId()));

        int quantity = req.quantity();
        if (showtime.getAvailableSeats() < quantity) {
            throw new ConflictException("Suất chiếu id=" + showtime.getId() + " chỉ còn "
                    + showtime.getAvailableSeats() + " ghế, không đủ " + quantity + " ghế");
        }

        long total = tinhTongTien(showtime.getPrice(), quantity, customer.getMemberLevel());

        // Lỗi thanh toán -> ném PaymentFailedException ra khỏi phương thức -> rollback, ghế chưa bị trừ.
        String paymentRef = paymentGateway.charge(customer.getId(), total);

        showtime.setAvailableSeats(showtime.getAvailableSeats() - quantity);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(total);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        return BookingResponse.from(bookingRepository.save(booking));
    }

    public BookingResponse getById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        return BookingResponse.from(booking);
    }

    /**
     * Huỷ vé: đổi trạng thái sang CANCELLED và trả ghế về suất chiếu, cùng một transaction.
     * Khoá dòng vé trước, rồi khoá dòng suất chiếu (luôn theo thứ tự này) để hai lượt huỷ cùng một vé
     * không thể cùng cộng ghế lại hai lần.
     */
    @Transactional
    public BookingResponse cancel(Long id) {
        Booking booking = bookingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        if (CANCELLED.equals(booking.getStatus())) {
            throw new ConflictException("Vé id=" + id + " đã được huỷ trước đó");
        }
        Showtime showtime = showtimeRepository.findByIdForUpdate(booking.getShowtime().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu của vé id=" + id));
        showtime.setAvailableSeats(showtime.getAvailableSeats() + booking.getQuantity());
        booking.setStatus(CANCELLED);
        return BookingResponse.from(booking);
    }

    /** Giá vé x số lượng; khách GOLD giảm 10% (khớp dữ liệu mẫu, ví dụ 2 x 120000 -> 216000). */
    static long tinhTongTien(long price, int quantity, String memberLevel) {
        long base = price * quantity;
        return "GOLD".equals(memberLevel) ? base * 90 / 100 : base;
    }
}
