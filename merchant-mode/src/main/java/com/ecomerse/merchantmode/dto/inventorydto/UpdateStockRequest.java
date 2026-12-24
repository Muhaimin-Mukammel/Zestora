package com.ecomerse.merchantmode.dto.inventorydto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateStockRequest(
        @NotNull @Positive Integer onHand,
        @NotNull @Positive Integer reserved
) {}
