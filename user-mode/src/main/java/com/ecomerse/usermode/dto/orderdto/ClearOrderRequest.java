package com.ecomerse.usermode.dto.orderdto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ClearOrderRequest(
        @NotNull UUID order_id
) {
}
