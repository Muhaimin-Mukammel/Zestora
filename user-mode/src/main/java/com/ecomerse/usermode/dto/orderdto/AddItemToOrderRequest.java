package com.ecomerse.usermode.dto.orderdto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record AddItemToOrderRequest(
        @NotNull UUID order_id,
        @NotNull UUID product_id,
        @Positive int quantity
) {
}
