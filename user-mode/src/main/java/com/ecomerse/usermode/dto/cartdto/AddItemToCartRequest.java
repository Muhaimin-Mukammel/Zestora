package com.ecomerse.usermode.dto.cartdto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record AddItemToCartRequest(
        @NotNull UUID product_id,
        @Positive Integer quantity
) {
}
