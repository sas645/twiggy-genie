-- The order that this line of the chat placed. Orders from other AI apps have no chat with us, so nothing points to them.
alter table chat_messages add column order_id bigint references orders (id);
