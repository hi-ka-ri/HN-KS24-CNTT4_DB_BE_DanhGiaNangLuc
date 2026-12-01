-- I3. Vé đã xác nhận của khách GOLD (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- – tệp sql/intern/i3_ve_khach_gold.sql
-- • Liệt kê các vé CONFIRMED của những khách có hạng thành viên GOLD.
-- • Cột kết quả: booking_id, full_name, title (tên phim), total_amount.
-- • Sắp xếp: total_amount giảm dần; bằng nhau thì theo booking_id tăng dần.
select
    b.id as booking_id,
    c.full_name as full_name,
    m.title as title,
    b.total_amount as total_amount
from bookings b
join customers c on b.customer_id = c.id
join showtimes s on b.showtime_id = s.id
join movies m on s.movie_id = m.id
where b.status = 'CONFIRMED' and c.member_level = 'GOLD'
order by total_amount desc, booking_id asc;
