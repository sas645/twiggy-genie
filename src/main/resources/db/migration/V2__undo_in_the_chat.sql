-- What was in the cart before the last change made in this chat, like D0001:2,D0004:1. An empty text is an empty cart.
alter table conversations add column cart_before varchar(1000);
