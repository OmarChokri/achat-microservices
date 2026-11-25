package com.achat.orders.readmodel;

import java.util.List;

public record OrderListResponse(List<OrderView> orders) {
    public OrderListResponse {
        orders = List.copyOf(orders);
    }
}
