-- A link that lets friends put dishes into the cart of the person who made it (the host).
create table group_orders (
    code          varchar(40) primary key,  -- random, the last part of the link
    host_id       bigint not null references users (id),
    restaurant_id varchar(4) not null references restaurants (id),
    created_at    timestamp with time zone not null,
    closes_at     timestamp with time zone not null
);
create index group_orders_by_host on group_orders (host_id);

-- Who asked for what. The cart itself stays the truth: the host may take a dish off again.
create table group_wishes (
    code     varchar(40) not null references group_orders (code),
    user_id  bigint not null references users (id),
    person   varchar(60) not null,
    dish_id  varchar(5) not null references dishes (id),
    quantity int not null check (quantity > 0),
    primary key (code, user_id, dish_id)
);
