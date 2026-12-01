package vn.rikkei.cinemabox.common;

/**
 * Ném ra khi yêu cầu hợp lệ về cú pháp nhưng xung đột với trạng thái hiện tại
 * (email trùng, hết ghế, vé đã huỷ rồi...). GlobalExceptionHandler chuyển thành 409 CONFLICT.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
