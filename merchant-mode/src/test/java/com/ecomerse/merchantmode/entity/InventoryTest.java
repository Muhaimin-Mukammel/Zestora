package com.ecomerse.merchantmode.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventoryTest {

    @Test
    @DisplayName("should return onHand minus reserved as available stock")
    void getAvailable_shouldReturnOnHandMinusReserved() {
        Inventory inventory = new Inventory(null, 100);
        inventory.reserve(30);

        assertEquals(70, inventory.getAvailable());
        assertEquals(100, inventory.getOnHand());
        assertEquals(30, inventory.getReserved());
    }

    @Test
    @DisplayName("should increase onHand when restock quantity is positive")
    void restock_shouldIncreaseOnHand() {
        Inventory inventory = new Inventory(null, 50);

        inventory.restock(25);

        assertEquals(75, inventory.getOnHand());
        assertEquals(75, inventory.getAvailable());
    }

    @Test
    @DisplayName("should throw when restock quantity is zero or negative")
    void restock_whenQuantityNotPositive_shouldThrow() {
        Inventory inventory = new Inventory(null, 50);

        assertThrows(IllegalArgumentException.class, () -> inventory.restock(0));
        assertThrows(IllegalArgumentException.class, () -> inventory.restock(-5));
        assertEquals(50, inventory.getOnHand());
    }

    @Test
    @DisplayName("should increase reserved when enough available stock exists")
    void reserve_shouldIncreaseReserved() {
        Inventory inventory = new Inventory(null, 40);

        inventory.reserve(15);

        assertEquals(15, inventory.getReserved());
        assertEquals(25, inventory.getAvailable());
        assertEquals(40, inventory.getOnHand());
    }

    @Test
    @DisplayName("should throw when reserve quantity is not positive")
    void reserve_whenQuantityNotPositive_shouldThrow() {
        Inventory inventory = new Inventory(null, 40);

        assertThrows(IllegalArgumentException.class, () -> inventory.reserve(0));
        assertThrows(IllegalArgumentException.class, () -> inventory.reserve(-1));
    }

    @Test
    @DisplayName("should throw when not enough available stock to reserve")
    void reserve_whenInsufficientAvailable_shouldThrow() {
        Inventory inventory = new Inventory(null, 10);
        inventory.reserve(8);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> inventory.reserve(5));

        assertTrue(ex.getMessage().contains("Not enough available stock"));
        assertEquals(8, inventory.getReserved());
    }

    @Test
    @DisplayName("should decrease both reserved and onHand on confirmReservation")
    void confirmReservation_shouldDecreaseReservedAndOnHand() {
        Inventory inventory = new Inventory(null, 100);
        inventory.reserve(20);

        inventory.confirmReservation(15);

        assertEquals(5, inventory.getReserved());
        assertEquals(85, inventory.getOnHand());
        assertEquals(80, inventory.getAvailable());
    }

    @Test
    @DisplayName("should throw when confirm quantity is not positive")
    void confirmReservation_whenQuantityNotPositive_shouldThrow() {
        Inventory inventory = new Inventory(null, 50);
        inventory.reserve(10);

        assertThrows(IllegalArgumentException.class, () -> inventory.confirmReservation(0));
        assertThrows(IllegalArgumentException.class, () -> inventory.confirmReservation(-3));
    }

    @Test
    @DisplayName("should throw when not enough reserved stock to confirm")
    void confirmReservation_whenInsufficientReserved_shouldThrow() {
        Inventory inventory = new Inventory(null, 50);
        inventory.reserve(5);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> inventory.confirmReservation(10));

        assertTrue(ex.getMessage().contains("Not enough reserved stock to confirm"));
        assertEquals(5, inventory.getReserved());
        assertEquals(50, inventory.getOnHand());
    }

    @Test
    @DisplayName("should decrease only reserved on releaseReservation")
    void releaseReservation_shouldDecreaseReservedOnly() {
        Inventory inventory = new Inventory(null, 80);
        inventory.reserve(30);

        inventory.releaseReservation(12);

        assertEquals(18, inventory.getReserved());
        assertEquals(80, inventory.getOnHand());
        assertEquals(62, inventory.getAvailable());
    }

    @Test
    @DisplayName("should throw when release quantity is not positive")
    void releaseReservation_whenQuantityNotPositive_shouldThrow() {
        Inventory inventory = new Inventory(null, 50);
        inventory.reserve(10);

        assertThrows(IllegalArgumentException.class, () -> inventory.releaseReservation(0));
        assertThrows(IllegalArgumentException.class, () -> inventory.releaseReservation(-2));
    }

    @Test
    @DisplayName("should throw when not enough reserved stock to release")
    void releaseReservation_whenInsufficientReserved_shouldThrow() {
        Inventory inventory = new Inventory(null, 50);
        inventory.reserve(4);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> inventory.releaseReservation(10));

        assertTrue(ex.getMessage().contains("Not enough reserved stock to release"));
        assertEquals(4, inventory.getReserved());
    }
}