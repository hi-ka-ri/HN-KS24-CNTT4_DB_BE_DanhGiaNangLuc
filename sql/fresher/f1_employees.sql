-- F1. Lệnh CREATE TABLE employees (xem đề). Chỉ tạo bảng employees, không sửa bảng có sẵn.
create table employees(
    id bigint primary key auto_increment,
    full_name varchar(100) not null,
    email varchar(150) not null unique,
    role varchar(50) not null check(role in ('CASHIER','MANAGER','TECHNICIAN')),
    room_id bigint,
    constraint fk_employees_room_id foreign key (room_id) references rooms(id),
    salary bigint not null check(salary >= 4000000),
    hired_at timestamp not null default current_timestamp
);
