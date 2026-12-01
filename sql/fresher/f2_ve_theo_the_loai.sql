-- F2. Số phim và số vé theo thể loại (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- – tệp sql/fresher/f2_ve_theo_the_loai.sql
-- • Với mọi thể loại đang có trong bảng movies (kể cả thể loại chưa bán được vé),
-- tính số phim và số vé đã bán, chỉ tính vé CONFIRMED.
-- • Cột kết quả: genre, so_phim (số phim của thể loại, mỗi phim đếm một lần), so_ve
-- (tổng quantity). Thể loại chưa có vé CONFIRMED thì so_ve bằng 0, không để
-- NULL.
-- • Sắp xếp: so_ve giảm dần; bằng nhau thì theo genre tăng dần
select
    m.genre,
    count(distinct m.id) as so_phim,
    coalesce(sum(t.quantity),0) as so_ve
from movies m
left join showtimes s on m.id = s.movie_id
left join bookings b on s.id = b.showtime_id and b.status = 'CONFIRMED'
group by m.genre
order by so_ve desc, m.genre asc;
