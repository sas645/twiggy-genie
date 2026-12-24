package com.twiggy.order;

/** The life of an order, in this order. An order can be cancelled only in the first two steps. */
public enum OrderStatus { PLACED, ACCEPTED, PREPARING, OUT_FOR_DELIVERY, DELIVERED, CANCELLED }
