package com.ecomerse.merchantmode.service;

import com.ecomerse.merchantmode.dto.stockReservationdto.ReservationResponse;

import java.util.UUID;

public interface StockReservationService {
    ReservationResponse reserve(UUID productId, UUID clientId, Integer quantity);
    void confirm(UUID reservationId, UUID orderId, UUID clientId);
    void release(UUID reservationId, UUID clientId);
    void expireOldReservations();
}
