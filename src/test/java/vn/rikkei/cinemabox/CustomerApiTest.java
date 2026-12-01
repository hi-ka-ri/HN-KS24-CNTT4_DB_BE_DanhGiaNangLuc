package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Test API khách hàng (Pha 1): tạo, xem, danh sách, kiểm tra dữ liệu, lỗi. */
@SpringBootTest
@AutoConfigureMockMvc
class CustomerApiTest {

    @Autowired
    private MockMvc mvc;

    private static String emailMoi() {
        return "test-" + UUID.randomUUID() + "@example.com";
    }

    @Test
    void taoKhachHangMacDinhHangStandard() throws Exception {
        String email = emailMoi();
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Khách Mới\",\"email\":\"" + email + "\",\"phone\":\"0987654321\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Khách Mới"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void emailTrungThiBao409() throws Exception {
        // an.nguyen@example.com đã có trong dữ liệu mẫu (so sánh không phân biệt hoa thường)
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Trùng Email\",\"email\":\"AN.NGUYEN@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    void duLieuSaiThiBao400KemChiTiet() throws Exception {
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"  \",\"email\":\"khong-phai-email\",\"phone\":\"abc\",\"memberLevel\":\"VIP\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details", hasSize(4)));
    }

    @Test
    void xemKhachHangTheoId() throws Exception {
        mvc.perform(get("/api/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.memberLevel").value("GOLD"));

        mvc.perform(get("/api/customers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/customers/999999"));

        mvc.perform(get("/api/customers/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void danhSachCoPhanTrang() throws Exception {
        mvc.perform(get("/api/customers?page=0&size=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(8)))
                .andExpect(jsonPath("$.content[0].id").value(1));
    }
}
