package com.ecomerse.merchantmode.dto.inventorydto;

import jakarta.validation.constraints.NotNull;

public record AdjustStockRequest(
        @NotNull Integer change
) {
}
