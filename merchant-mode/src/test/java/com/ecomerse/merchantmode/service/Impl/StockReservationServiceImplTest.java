package com.ecomerse.merchantmode.service.Impl;

import com.ecomerse.merchantmode.dto.stockReservationdto.ReservationResponse;
import com.ecomerse.merchantmode.entity.Inventory;
import com.ecomerse.merchantmode.entity.Product;
import com.ecomerse.merchantmode.entity.StockReservation;
import com.ecomerse.merchantmode.entity.Store;
import com.ecomerse.merchantmode.repository.InventoryRepository;
import com.ecomerse.merchantmode.repository.ProductRepository;
import com.ecomerse.merchantmode.repository.StockReservationRepository;
import com.ecomerse.merchantmode.status.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockReservationServiceImplTest {

    @Mock
    private StockReservationRepository stockReservationRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    @Mock
    private Product product;

    @Mock
    private Store store;

    @Mock
    private Inventory inventory;

    private StockReservationServiceImpl service;

    private UUID productId;
    private UUID clientId;
    private UUID storeId;
    private UUID reservationId;
    private UUID orderId;

    @BeforeEach
    void setUp() {
        service = new StockReservationServiceImpl(
                stockReservationRepository,
                inventoryRepository,
                productRepository,
                new TransactionTemplate(transactionManager));

        productId = UUID.randomUUID();
        clientId = UUID.randomUUID();
        storeId = UUID.randomUUID();
        reservationId = UUID.randomUUID();
        orderId = UUID.randomUUID();

        lenient().when(product.getStore()).thenReturn(store);
        lenient().when(store.getPublicStoreId()).thenReturn(storeId);
    }

    private StockReservation activeReservation(int quantity) {
        return new StockReservation(productId, storeId, clientId, quantity,
                Instant.now().plus(Duration.ofMinutes(10)));
    }

    private StockReservation expiredReservation(int quantity) {
        return new StockReservation(productId, storeId, clientId, quantity,
                Instant.now().minus(Duration.ofMinutes(1)));
    }

    private ObjectOptimisticLockingFailureException lockFailure() {
        return new ObjectOptimisticLockingFailureException(Inventory.class, productId);
    }

    private ResponseStatusException assertStatus(HttpStatus expected, Executable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action);
        assertEquals(expected, ex.getStatusCode());
        return ex;
    }

    private void givenReservation(StockReservation reservation) {
        when(stockReservationRepository.findById(reservation.getReservationId()))
                .thenReturn(Optional.of(reservation));
    }

    private void givenInventory() {
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));
    }

    @Test
    @DisplayName("reserve: should reserve stock and return response")
    void reserve_success() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        givenInventory();
        when(stockReservationRepository.save(any(StockReservation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = service.reserve(productId, clientId, 5);

        assertEquals(productId, response.productId());
        assertEquals(5, response.quantity());
        verify(inventory).reserve(5);
        verify(inventoryRepository).save(inventory);
        verify(stockReservationRepository).save(any(StockReservation.class));
    }

    @Test
    @DisplayName("reserve: should throw 400 when quantity is null")
    void reserve_nullQuantity_shouldThrow400() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.reserve(productId, clientId, null));
        verifyNoInteractions(productRepository, inventoryRepository, stockReservationRepository);
    }

    @Test
    @DisplayName("reserve: should throw 400 when quantity is zero or negative")
    void reserve_invalidQuantity_shouldThrow400() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.reserve(productId, clientId, 0));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.reserve(productId, clientId, -3));
        verifyNoInteractions(productRepository, inventoryRepository, stockReservationRepository);
    }

    @Test
    @DisplayName("reserve: should throw 404 when product not found")
    void reserve_productNotFound_shouldThrow404() {
        when(productRepository.findById(productId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.reserve(productId, clientId, 2));
        verifyNoInteractions(inventoryRepository, stockReservationRepository);
    }

    @Test
    @DisplayName("reserve: should throw 406 when inventory not found")
    void reserve_inventoryNotFound_shouldThrow406() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_ACCEPTABLE, () -> service.reserve(productId, clientId, 2));
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("reserve: should throw 409 when stock is insufficient")
    void reserve_insufficientStock_shouldThrow409() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        givenInventory();
        doThrow(new IllegalStateException("Insufficient stock")).when(inventory).reserve(50);

        ResponseStatusException ex = assertStatus(HttpStatus.CONFLICT,
                () -> service.reserve(productId, clientId, 50));

        assertEquals("Insufficient stock", ex.getReason());
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("reserve: should retry on optimistic lock failure and then succeed")
    void reserve_optimisticLockThenSuccess() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure()).thenReturn(inventory);
        when(stockReservationRepository.save(any(StockReservation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = service.reserve(productId, clientId, 4);

        assertEquals(4, response.quantity());
        verify(inventoryRepository, times(2)).findByProductProductId(productId);
    }

    @Test
    @DisplayName("reserve: should throw 409 after max retries")
    void reserve_optimisticLockExhausted_shouldThrow409() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure());

        assertStatus(HttpStatus.CONFLICT, () -> service.reserve(productId, clientId, 4));
        verify(inventoryRepository, times(3)).findByProductProductId(productId);
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("confirm: should confirm inventory and reservation")
    void confirm_success() {
        StockReservation reservation = activeReservation(3);
        givenReservation(reservation);
        givenInventory();

        service.confirm(reservation.getReservationId(), orderId, clientId);

        verify(inventory).confirmReservation(3);
        verify(inventoryRepository).save(inventory);
        verify(stockReservationRepository).save(reservation);
        assertEquals(ReservationStatus.CONFIRMED, reservation.getReservationStatus());
        assertEquals(orderId, reservation.getOrderId());
    }

    @Test
    @DisplayName("confirm: should throw 400 when reservation not found")
    void confirm_reservationNotFound_shouldThrow400() {
        when(stockReservationRepository.findById(reservationId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.confirm(reservationId, orderId, clientId));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("confirm: should throw 404 when reservation is not active")
    void confirm_notActive_shouldThrow404() {
        StockReservation reservation = activeReservation(3);
        reservation.setReservationStatus(ReservationStatus.RELEASED);
        givenReservation(reservation);

        assertStatus(HttpStatus.NOT_FOUND, () -> service.confirm(reservation.getReservationId(), orderId, clientId));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("confirm: should throw 406 when reservation has expired")
    void confirm_expired_shouldThrow406() {
        StockReservation reservation = expiredReservation(3);
        givenReservation(reservation);

        assertStatus(HttpStatus.NOT_ACCEPTABLE, () -> service.confirm(reservation.getReservationId(), orderId, clientId));
        assertEquals(ReservationStatus.ACTIVE, reservation.getReservationStatus());
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("confirm: should throw 404 when inventory not found")
    void confirm_inventoryNotFound_shouldThrow404() {
        StockReservation reservation = activeReservation(3);
        givenReservation(reservation);
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.confirm(reservation.getReservationId(), orderId, clientId));
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("confirm: should throw 409 when inventory rejects confirmation")
    void confirm_illegalState_shouldThrow409() {
        StockReservation reservation = activeReservation(3);
        givenReservation(reservation);
        givenInventory();
        doThrow(new IllegalStateException("Cannot confirm")).when(inventory).confirmReservation(3);

        assertStatus(HttpStatus.CONFLICT, () -> service.confirm(reservation.getReservationId(), orderId,  clientId));
        assertEquals(ReservationStatus.ACTIVE, reservation.getReservationStatus());
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("confirm: should retry on optimistic lock failure and then succeed")
    void confirm_optimisticLockThenSuccess() {
        StockReservation reservation = activeReservation(3);
        givenReservation(reservation);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure()).thenReturn(inventory);

        service.confirm(reservation.getReservationId(), orderId, clientId);

        assertEquals(ReservationStatus.CONFIRMED, reservation.getReservationStatus());
        verify(stockReservationRepository, times(2)).findById(reservation.getReservationId());
    }

    @Test
    @DisplayName("confirm: should throw 409 after max retries")
    void confirm_optimisticLockExhausted_shouldThrow409() {
        StockReservation reservation = activeReservation(3);
        givenReservation(reservation);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure());

        assertStatus(HttpStatus.CONFLICT, () -> service.confirm(reservation.getReservationId(), orderId,  clientId));
        verify(stockReservationRepository, times(3)).findById(reservation.getReservationId());
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("release: should release inventory and reservation")
    void release_success() {
        StockReservation reservation = activeReservation(2);
        givenReservation(reservation);
        givenInventory();

        service.release(reservation.getReservationId(), clientId);

        verify(inventory).releaseReservation(2);
        verify(inventoryRepository).save(inventory);
        verify(stockReservationRepository).save(reservation);
        assertEquals(ReservationStatus.RELEASED, reservation.getReservationStatus());
    }

    @Test
    @DisplayName("release: should throw 404 when reservation not found")
    void release_reservationNotFound_shouldThrow404() {
        when(stockReservationRepository.findById(reservationId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.release(reservationId, clientId));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("release: should throw 406 when reservation is not active")
    void release_notActive_shouldThrow406() {
        StockReservation reservation = activeReservation(2);
        reservation.setReservationStatus(ReservationStatus.CONFIRMED);
        givenReservation(reservation);

        assertStatus(HttpStatus.NOT_ACCEPTABLE, () -> service.release(reservation.getReservationId(),  clientId));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("release: should throw 404 when inventory not found")
    void release_inventoryNotFound_shouldThrow404() {
        StockReservation reservation = activeReservation(2);
        givenReservation(reservation);
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.release(reservation.getReservationId(), clientId));
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("release: should throw 409 when inventory rejects release")
    void release_illegalState_shouldThrow409() {
        StockReservation reservation = activeReservation(2);
        givenReservation(reservation);
        givenInventory();
        doThrow(new IllegalStateException("Cannot release")).when(inventory).releaseReservation(2);

        assertStatus(HttpStatus.CONFLICT, () -> service.release(reservation.getReservationId(), clientId));
        assertEquals(ReservationStatus.ACTIVE, reservation.getReservationStatus());
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("release: should retry on optimistic lock failure and then succeed")
    void release_optimisticLockThenSuccess() {
        StockReservation reservation = activeReservation(2);
        givenReservation(reservation);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure()).thenReturn(inventory);

        service.release(reservation.getReservationId(), clientId);

        assertEquals(ReservationStatus.RELEASED, reservation.getReservationStatus());
        verify(stockReservationRepository, times(2)).findById(reservation.getReservationId());
    }

    @Test
    @DisplayName("release: should throw 409 after max retries")
    void release_optimisticLockExhausted_shouldThrow409() {
        StockReservation reservation = activeReservation(2);
        givenReservation(reservation);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure());

        assertStatus(HttpStatus.CONFLICT, () -> service.release(reservation.getReservationId(),  clientId));
        verify(stockReservationRepository, times(3)).findById(reservation.getReservationId());
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("expire: should do nothing when no reservations are expired")
    void expire_noneExpired() {
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of());

        service.expireOldReservations();

        verify(stockReservationRepository, never()).findById(any());
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("expire: should expire reservations and release their stock")
    void expire_success() {
        StockReservation r1 = expiredReservation(2);
        StockReservation r2 = expiredReservation(7);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1, r2));
        givenReservation(r1);
        givenReservation(r2);
        givenInventory();

        service.expireOldReservations();

        verify(inventory).releaseReservation(2);
        verify(inventory).releaseReservation(7);
        verify(stockReservationRepository).save(r1);
        verify(stockReservationRepository).save(r2);
        assertEquals(ReservationStatus.EXPIRED, r1.getReservationStatus());
        assertEquals(ReservationStatus.EXPIRED, r2.getReservationStatus());
    }

    @Test
    @DisplayName("expire: should skip reservation that no longer exists")
    void expire_reservationMissing_shouldSkip() {
        StockReservation r1 = expiredReservation(2);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1));
        when(stockReservationRepository.findById(r1.getReservationId())).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.expireOldReservations());

        verifyNoInteractions(inventoryRepository);
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("expire: should skip reservation that is no longer active")
    void expire_notActive_shouldSkip() {
        StockReservation r1 = expiredReservation(2);
        r1.setReservationStatus(ReservationStatus.CONFIRMED);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1));
        givenReservation(r1);

        service.expireOldReservations();

        verifyNoInteractions(inventoryRepository);
        verify(stockReservationRepository, never()).save(any());
        assertEquals(ReservationStatus.CONFIRMED, r1.getReservationStatus());
    }

    @Test
    @DisplayName("expire: should still expire when inventory is missing")
    void expire_inventoryMissing_stillExpires() {
        StockReservation r1 = expiredReservation(2);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1));
        givenReservation(r1);
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());

        service.expireOldReservations();

        verify(inventoryRepository, never()).save(any());
        verify(stockReservationRepository).save(r1);
        assertEquals(ReservationStatus.EXPIRED, r1.getReservationStatus());
    }

    @Test
    @DisplayName("expire: should swallow IllegalStateException from inventory and still expire")
    void expire_inventoryIllegalState_stillExpires() {
        StockReservation r1 = expiredReservation(2);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1));
        givenReservation(r1);
        givenInventory();
        doThrow(new IllegalStateException("Reserved too low")).when(inventory).releaseReservation(2);

        assertDoesNotThrow(() -> service.expireOldReservations());

        verify(inventoryRepository, never()).save(any());
        verify(stockReservationRepository).save(r1);
        assertEquals(ReservationStatus.EXPIRED, r1.getReservationStatus());
    }

    @Test
    @DisplayName("expire: should retry on optimistic lock failure and then succeed")
    void expire_optimisticLockThenSuccess() {
        StockReservation r1 = expiredReservation(2);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1));
        givenReservation(r1);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure()).thenReturn(inventory);

        service.expireOldReservations();

        assertEquals(ReservationStatus.EXPIRED, r1.getReservationStatus());
        verify(stockReservationRepository, times(2)).findById(r1.getReservationId());
    }

    @Test
    @DisplayName("expire: should throw 409 after max retries and stop processing")
    void expire_optimisticLockExhausted_shouldThrow409() {
        StockReservation r1 = expiredReservation(2);
        StockReservation r2 = expiredReservation(3);
        when(stockReservationRepository.findByReservationStatusAndExpiredAtBefore(
                eq(ReservationStatus.ACTIVE), any(Instant.class))).thenReturn(List.of(r1, r2));
        givenReservation(r1);
        givenInventory();
        when(inventoryRepository.save(inventory)).thenThrow(lockFailure());

        assertStatus(HttpStatus.CONFLICT, () -> service.expireOldReservations());

        verify(stockReservationRepository, times(3)).findById(r1.getReservationId());
        verify(stockReservationRepository, never()).findById(r2.getReservationId());
        assertEquals(ReservationStatus.ACTIVE, r1.getReservationStatus());
    }
}