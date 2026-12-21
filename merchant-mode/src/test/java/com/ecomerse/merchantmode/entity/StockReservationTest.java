package com.ecomerse.merchantmode.entity;

import com.ecomerse.merchantmode.status.ReservationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StockReservationTest {

    private final UUID PUBLIC_STORE_ID = UUID.randomUUID();
    private final UUID PRODUCT_ID = UUID.randomUUID();
    private final UUID CLIENT_ID = UUID.randomUUID();

    @Test
    @DisplayName("constructor should set status to ACTIVE")
    void constructor_shouldSetStatusActive() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));

        assertEquals(ReservationStatus.ACTIVE, reservation.getReservationStatus());
        assertNull(reservation.getOrderId());
    }

    @Test
    @DisplayName("confirm should set CONFIRMED and store orderId")
    void confirm_shouldSetConfirmedAndOrderId() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));
        UUID orderId = UUID.randomUUID();

        reservation.confirm(orderId);

        assertEquals(ReservationStatus.CONFIRMED, reservation.getReservationStatus());
        assertEquals(orderId, reservation.getOrderId());
    }

    @Test
    @DisplayName("confirm should throw when not ACTIVE")
    void confirm_whenNotActive_shouldThrow() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));
        reservation.release();

        assertThrows(IllegalStateException.class, () -> reservation.confirm(UUID.randomUUID()));
    }

    @Test
    @DisplayName("release should set RELEASED")
    void release_shouldSetReleased() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));

        reservation.release();

        assertEquals(ReservationStatus.RELEASED, reservation.getReservationStatus());
    }

    @Test
    @DisplayName("release should throw when not ACTIVE")
    void release_whenNotActive_shouldThrow() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));
        reservation.confirm(UUID.randomUUID());

        assertThrows(IllegalStateException.class, reservation::release);
    }

    @Test
    @DisplayName("expire should set EXPIRED")
    void expire_shouldSetExpired() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));

        reservation.expire();

        assertEquals(ReservationStatus.EXPIRED, reservation.getReservationStatus());
    }

    @Test
    @DisplayName("expire should throw when not ACTIVE")
    void expire_whenNotActive_shouldThrow() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));
        reservation.release();

        assertThrows(IllegalStateException.class, reservation::expire);
    }

    @Test
    @DisplayName("isExpired should return true when expiredAt is past")
    void isExpired_whenPast_shouldReturnTrue() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                3, Instant.now().minus(1, ChronoUnit.MINUTES));

        assertTrue(reservation.isExpired());
    }

    @Test
    @DisplayName("isExpired should return false when expiredAt is future")
    void isExpired_whenFuture_shouldReturnFalse() {
        StockReservation reservation = new StockReservation(
                PRODUCT_ID, PUBLIC_STORE_ID, CLIENT_ID,
                5, Instant.now().plus(20, ChronoUnit.MINUTES));

        assertFalse(reservation.isExpired());
    }
}