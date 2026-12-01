-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select
    m.title as title,
    r.name as room_name,
    s.start_time as start_time,
    s.available_seats as available_seats
from showtimes s
join movies m ON s.movie_id = m.id
join rooms r ON s.room_id = r.id
where s.start_time >= '2026-12-05 18:00:00'
and s.start_time < '2026-12-05 23:59:59'
and s.available_seats > 0
order by s.start_time asc, r.name asc;