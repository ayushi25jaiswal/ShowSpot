create table booking (
    amount integer not null,
    booked_by_id bigint not null,
    created_at datetime(6) not null,
    expires_at datetime(6),
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    checkout_key varchar(255),
    order_id varchar(255) unique,
    payment_id varchar(255) unique,
    booking_status enum ('CANCELLED','CONFIRMED','IN_PROGRESS','PENDING'),
    primary key (id)
);

create table booking_show_seats (
    booking_id bigint not null,
    show_seats_id bigint not null
);

create table cities (
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    name varchar(255),
    primary key (id)
);

create table movie (
    duration integer not null,
    rating integer not null,
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    name varchar(255),
    primary key (id)
);

create table movie_features_list (
    movie_id bigint not null,
    features_list enum ('IMAX','THREE_D','TWO_D')
);

create table movie_languages (
    movie_id bigint not null,
    languages enum ('ENGLISH','HINDI','PUNJABI')
);

create table payment (
    amount integer not null,
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    reference_id varchar(255),
    payment_mode enum ('CARD','UPI'),
    payment_status enum ('FAILED','PENDING','SUCCESS'),
    primary key (id)
);

create table screen (
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    name varchar(255),
    primary key (id)
);

create table screen_features_supported (
    features_supported tinyint check ((features_supported between 0 and 2)),
    screen_id bigint not null
);

create table screen_seats (
    screen_id bigint not null,
    seats_id bigint not null unique
);

create table seat (
    col_number integer not null,
    seat_row integer not null,
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    seat_type_id bigint,
    name varchar(255),
    primary key (id)
);

create table seat_type (
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    seat_type varchar(255),
    primary key (id)
);

create table shows (
    created_at datetime(6) not null,
    end_time timestamp(6),
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    movie_id bigint,
    screen_id bigint,
    start_time timestamp(6),
    primary key (id)
);

create table shows_features (
    features tinyint check ((features between 0 and 2)),
    shows_id bigint not null
);

create table show_seat (
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    seat_id bigint,
    show_id bigint,
    show_seat_status enum ('AVAILABLE','BLOCKED','BOOKED'),
    primary key (id),
    unique (show_id, seat_id)
);

create table show_seat_type (
    price integer not null,
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    seat_type_id bigint,
    show_id bigint,
    primary key (id),
    unique (show_id, seat_type_id)
);

create table theater (
    city_id bigint,
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    name varchar(255),
    primary key (id)
);

create table theater_screens (
    screens_id bigint not null unique,
    theater_id bigint not null
);

create table users (
    created_at datetime(6) not null,
    id bigint auto_increment,
    last_modified_at datetime(6) not null,
    email varchar(255) not null unique,
    name varchar(255),
    password varchar(255),
    phone_number varchar(255),
    primary key (id)
);

alter table booking add foreign key (booked_by_id) references users (id);
alter table booking_show_seats add foreign key (show_seats_id) references show_seat (id);
alter table booking_show_seats add foreign key (booking_id) references booking (id);
alter table movie_features_list add foreign key (movie_id) references movie (id);
alter table movie_languages add foreign key (movie_id) references movie (id);
alter table screen_features_supported add foreign key (screen_id) references screen (id);
alter table screen_seats add foreign key (seats_id) references seat (id);
alter table screen_seats add foreign key (screen_id) references screen (id);
alter table seat add foreign key (seat_type_id) references seat_type (id);
alter table shows add foreign key (movie_id) references movie (id);
alter table shows add foreign key (screen_id) references screen (id);
alter table shows_features add foreign key (shows_id) references shows (id);
alter table show_seat add foreign key (seat_id) references seat (id);
alter table show_seat add foreign key (show_id) references shows (id);
alter table show_seat_type add foreign key (seat_type_id) references seat_type (id);
alter table show_seat_type add foreign key (show_id) references shows (id);
alter table theater add foreign key (city_id) references cities (id);
alter table theater_screens add foreign key (screens_id) references screen (id);
alter table theater_screens add foreign key (theater_id) references theater (id);
