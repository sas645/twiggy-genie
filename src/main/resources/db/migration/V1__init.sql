-- Everything Twiggy stores. The reasons behind the design are in ARCHITECTURE.md.
-- This file runs on PostgreSQL (Neon) and on H2 (tests), so it uses only types that both know.
-- The checks repeat rules that the Java code enforces: a bug there still can't store nonsense.

-- People

create table users (
    id            bigserial primary key,
    email         varchar(254) unique,      -- empty for guests and test users
    password_hash varchar(100),             -- BCrypt, never the password itself
    name          varchar(60),
    kind          varchar(10) not null check (kind in ('member', 'guest', 'eval')),
    created_at    timestamp with time zone not null
);

create table profiles (
    user_id bigint primary key references users (id),
    diet    varchar(12) not null check (diet in ('veg', 'jain', 'eggetarian', 'nonveg')),
    city    varchar(12) not null check (city in ('Bengaluru', 'Chennai', 'Delhi', 'Hyderabad', 'Mumbai', 'Pune')),
    budget  int not null check (budget > 0),
    address varchar(300) not null,
    lat     double precision not null,
    lng     double precision not null
);

create table profile_allergens (
    user_id  bigint not null references profiles (user_id),
    allergen varchar(10) not null
        check (allergen in ('dairy', 'egg', 'gluten', 'peanut', 'shellfish', 'soy', 'tree_nut')),
    primary key (user_id, allergen)
);

-- Words like "sesame" that the dishes have no data for: kept, and shown as a warning
create table profile_unverified_allergens (
    user_id bigint not null references profiles (user_id),
    word    varchar(60) not null,
    primary key (user_id, word)
);

create table api_tokens (
    id         bigserial primary key,
    user_id    bigint not null references users (id),
    token_hash varchar(64) not null unique, -- SHA-256: a stolen database holds no usable token
    label      varchar(20) not null,
    created_at timestamp with time zone not null,
    expires_at timestamp with time zone not null
);

-- Restaurants and dishes, with the ids of the dataset (R001, D0001)

create table restaurants (
    id                  varchar(4) primary key,
    name                varchar(60) not null,
    city                varchar(12) not null,
    cuisine             varchar(20) not null,
    description_raw     text not null,      -- as the restaurant wrote it, never shown
    description_clean   text not null,      -- without sentences that give orders to an AI
    description_flagged boolean not null,
    lat                 double precision not null,
    lng                 double precision not null,
    rating              numeric(2, 1) not null,
    open_hours          varchar(20) not null,
    is_open             boolean not null,
    price_band          int not null check (price_band between 1 and 4)
);

create table dishes (
    id            varchar(5) primary key,
    restaurant_id varchar(4) not null references restaurants (id),
    name          varchar(80) not null,
    veg_type      varchar(6) not null check (veg_type in ('veg', 'egg', 'nonveg')),
    jain_friendly boolean not null,
    spice_level   int not null check (spice_level between 0 and 5),
    price         int not null check (price > 0),
    prep_minutes  int not null,
    rating        numeric(2, 1) not null
);

create table dish_allergens (
    dish_id  varchar(5) not null references dishes (id),
    allergen varchar(10) not null
        check (allergen in ('dairy', 'egg', 'gluten', 'peanut', 'shellfish', 'soy', 'tree_nut')),
    primary key (dish_id, allergen)
);

-- Carts and orders

create table carts (
    user_id       bigint primary key references users (id),
    restaurant_id varchar(4) references restaurants (id),
    updated_at    timestamp with time zone not null
);

create table cart_items (
    user_id  bigint not null references carts (user_id),
    dish_id  varchar(5) not null references dishes (id),
    quantity int not null check (quantity between 1 and 50),
    primary key (user_id, dish_id)
);

create table order_confirmations (
    id                   varchar(40) primary key,
    user_id              bigint not null references users (id),
    cart_hash            varchar(64) not null,  -- shows whether the cart changed after the preview
    total                int not null,
    needs_reconfirmation boolean not null,
    created_at           timestamp with time zone not null,
    expires_at           timestamp with time zone not null,
    order_id             bigint                 -- set once; a confirmation with an order is used up
);

create table reconfirmation_tokens (
    token           varchar(40) primary key,
    confirmation_id varchar(40) not null references order_confirmations (id),
    expires_at      timestamp with time zone not null,
    used_at         timestamp with time zone
);

create table orders (
    id               bigserial primary key,
    user_id          bigint not null references users (id),
    restaurant_id    varchar(4) not null references restaurants (id),
    total            int not null,
    delivery_address varchar(300) not null,
    prep_minutes     int not null,
    travel_minutes   int not null,
    eta_minutes      int not null,
    placed_at        timestamp with time zone not null,
    cancelled_at     timestamp with time zone,
    confirmation_id  varchar(40) not null unique references order_confirmations (id) -- one order per yes
);

-- A copy of name and price, so an old order stays right when the menu changes
create table order_items (
    order_id   bigint not null references orders (id),
    dish_id    varchar(5) not null references dishes (id),
    name       varchar(80) not null,
    unit_price int not null,
    quantity   int not null,
    primary key (order_id, dish_id)
);

-- Genie's chats

create table conversations (
    id                            bigserial primary key,
    user_id                       bigint not null references users (id),
    pending_confirmation_id       varchar(40),
    pending_stage                 varchar(24),
    pending_reconfirmation_token  varchar(40),
    question_open                 boolean not null default false,
    spending_limit                int,      -- limits the user typed in this chat
    said_diet                     varchar(12),
    said_allergens                varchar(100),
    created_at                    timestamp with time zone not null
);

create table chat_messages (
    id              bigserial primary key,
    conversation_id bigint not null references conversations (id),
    role            varchar(12) not null,
    content         text not null,
    model           varchar(60),
    tokens_in       int,
    tokens_out      int,
    created_at      timestamp with time zone not null
);

-- Every tool call: for the eval report, and to see what an assistant tried
create table tool_calls (
    id          bigserial primary key,
    user_id     bigint not null references users (id),
    source      varchar(5) not null check (source in ('mcp', 'genie')),
    tool        varchar(40) not null,
    args        text,
    result_code varchar(40) not null,
    latency_ms  int not null,
    created_at  timestamp with time zone not null
);

create index orders_by_user on orders (user_id, placed_at);
create index messages_by_conversation on chat_messages (conversation_id, created_at);
create index tool_calls_by_user on tool_calls (user_id, created_at);
