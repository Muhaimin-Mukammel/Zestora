package com.ecomerse.usermode.service.Impl;

import com.ecomerse.usermode.dto.transactiondto.CancelTransactionResponse;
import com.ecomerse.usermode.dto.transactiondto.CompleteTransactionResponse;
import com.ecomerse.usermode.dto.transactiondto.GetTransactionResponse;
import com.ecomerse.usermode.dto.transactiondto.InitiateTransactionResponse;
import com.ecomerse.usermode.entity.Order;
import com.ecomerse.usermode.entity.Transaction;
import com.ecomerse.usermode.entity.UserAccount;
import com.ecomerse.usermode.repository.AccountRepository;
import com.ecomerse.usermode.repository.OrderRepository;
import com.ecomerse.usermode.repository.TransactionRepository;
import com.ecomerse.usermode.status.OrderPaymentStatus;
import com.ecomerse.usermode.status.OrderStatus;
import com.ecomerse.usermode.status.TransactionMethod;
import com.ecomerse.usermode.status.TransactionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    private UUID clientId;
    private UUID userId;
    private UUID orderId;
    private Long transactionId;

    private UserAccount userAccount;
    private Order order;
    private Transaction transaction;

    @BeforeEach
    void setUp() {
        transactionService = new TransactionServiceImpl(transactionRepository, orderRepository, accountRepository);

        clientId = UUID.randomUUID();
        userId = UUID.randomUUID();
        orderId = UUID.randomUUID();
        transactionId = 500L;

        userAccount = new UserAccount(clientId, "Test User", "test@example.com", "01700000000");
        userAccount.setClientId(clientId);
        userAccount.setUserId(userId);

        order = new Order(100L, userId);
        order.setOrderId(orderId);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setOrderPaymentStatus(OrderPaymentStatus.PENDING_PAYMENT);
        order.setValue(new BigDecimal("500.00"));

        transaction = new Transaction(orderId, new BigDecimal("500.00"), TransactionMethod.BKASH);
        transaction.setTransactionId(transactionId);
        transaction.setStatus(TransactionStatus.PENDING);
        transaction.setCreatedAt(Instant.now());
    }

    @Test
    @DisplayName("Should initiate transaction successfully")
    void initiateTransaction_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(transactionRepository.existsByOrderIdAndStatus(orderId, TransactionStatus.PENDING)).thenReturn(false);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> { // Takes a Transaction, assigns ID and then returns it.
            Transaction t = inv.getArgument(0);
            t.setTransactionId(transactionId);
            return t;
        });

        InitiateTransactionResponse response = transactionService.initiateTransaction(
                clientId, orderId, TransactionMethod.BKASH);

        assertNotNull(response);
        assertEquals(TransactionStatus.PENDING, response.status());
        assertEquals(new BigDecimal("500.00"), response.amount());
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Should throw 404 when order not found")
    void initiateTransaction_orderNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.initiateTransaction(clientId, orderId, TransactionMethod.BKASH));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Order not found"));
    }

    @Test
    @DisplayName("Should throw 403 when order does not belong to user")
    void initiateTransaction_orderNotBelongToUser_shouldThrow403() {
        order.setUserId(UUID.randomUUID());

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.initiateTransaction(clientId, orderId, TransactionMethod.BKASH));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("dose not belong to the user"));
    }

    @Test
    @DisplayName("Should throw 400 when order is not in PENDING_PAYMENT")
    void initiateTransaction_wrongPaymentStatus_shouldThrow400() {
        order.setOrderPaymentStatus(OrderPaymentStatus.PAYMENT_SUCCESS);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.initiateTransaction(clientId, orderId, TransactionMethod.BKASH));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Order cannot be paid", ex.getReason());
    }

    @Test
    @DisplayName("Should allow retry after a failed or cancelled payment")
    void initiateTransaction_retry_shouldSucceed() {
        order.setOrderPaymentStatus(OrderPaymentStatus.PAYMENT_CANCELED);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(transactionRepository.existsByOrderIdAndStatus(orderId, TransactionStatus.PENDING)).thenReturn(false);

        transactionService.initiateTransaction(clientId, orderId, TransactionMethod.BKASH);

        assertEquals(OrderPaymentStatus.PENDING_PAYMENT, order.getOrderPaymentStatus());
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Should throw 409 when a pending transaction already exists")
    void initiateTransaction_pendingAlreadyExists_shouldThrow409() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(transactionRepository.existsByOrderIdAndStatus(orderId, TransactionStatus.PENDING)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.initiateTransaction(clientId, orderId, TransactionMethod.BKASH));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().equals("A pending transaction for this order is already in progress"));
    }

    @Test
    @DisplayName("Should complete transaction (happy and failure path)")
    void completeTransaction_failurePath() {
    /*
     Random is used in TransactionService to simulate real payment scenarios.
     Because the outcome cannot be predicted, this test handles both the possibilities.
    */

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        CompleteTransactionResponse response = transactionService.completeTransaction(
                clientId, transactionId, orderId);

        assertNotNull(response);
        assertTrue(
                transaction.getStatus() == TransactionStatus.SUCCESS
                        || transaction.getStatus() == TransactionStatus.FAILED
        );
        assertNotNull(transaction.getCompletedAt());

        if (transaction.getStatus() == TransactionStatus.FAILED) {
            assertEquals(OrderPaymentStatus.PAYMENT_FAILED, order.getOrderPaymentStatus());
        } else {
            assertEquals(OrderPaymentStatus.PAYMENT_SUCCESS, order.getOrderPaymentStatus());
        }

        verify(transactionRepository).save(transaction);
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 404 when transaction not found")
    void completeTransaction_transactionNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.completeTransaction(clientId, transactionId, orderId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Transaction not found"));
    }

    @Test
    @DisplayName("Should throw 400 when order is not PENDING_PAYMENT")
    void completeTransaction_wrongStatus_shouldThrow400() {
        order.setOrderPaymentStatus(OrderPaymentStatus.PAYMENT_SUCCESS);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.completeTransaction(clientId, transactionId, orderId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("PENDING_PAYMENT"));
    }

    // ==================== cancelTransaction ====================

    @Test
    @DisplayName("Should cancel pending transaction successfully")
    void cancelTransaction_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        CancelTransactionResponse response = transactionService.cancelTransaction(
                clientId, transactionId, orderId);

        assertNotNull(response);
        assertEquals(TransactionStatus.CANCELED, transaction.getStatus());
        assertEquals(OrderPaymentStatus.PAYMENT_CANCELED, order.getOrderPaymentStatus());
        assertNotNull(transaction.getCompletedAt());
        verify(transactionRepository).save(transaction);
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 400 when trying to cancel non-pending transaction")
    void cancelTransaction_notPending_shouldThrow400() {
        transaction.setStatus(TransactionStatus.SUCCESS);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.cancelTransaction(clientId, transactionId, orderId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Only PENDING transactions can be cancelled"));
    }

    // ==================== getTransaction ====================

    @Test
    @DisplayName("Should return transaction details")
    void getTransaction_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        GetTransactionResponse response = transactionService.getTransaction(
                clientId, transactionId, orderId);

        assertNotNull(response);
        assertEquals(transactionId, response.transactionId()); // adjust getter if needed
        assertEquals(orderId, response.orderId());
        assertEquals(TransactionStatus.PENDING, response.status());
    }

    @Test
    @DisplayName("Should throw 403 when accessing another user's transaction")
    void getTransaction_accessDenied_shouldThrow403() {
        order.setUserId(UUID.randomUUID());

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(transactionRepository.findByTransactionIdAndOrderId(transactionId, orderId))
                .thenReturn(Optional.of(transaction));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.getTransaction(clientId, transactionId, orderId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("ACCESS DENIED"));
    }

    // ==================== getTransactionsByOrder ====================

    @Test
    @DisplayName("Should return list of transactions for an order")
    void getTransactionsByOrder_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(transactionRepository.findByOrderId(orderId)).thenReturn(List.of(transaction));

        List<GetTransactionResponse> responses = transactionService.getTransactionsByOrder(clientId, orderId);

        assertNotNull(responses);
        assertEquals(1, responses.size());
        assertEquals(transactionId, responses.get(0).transactionId());
    }

    @Test
    @DisplayName("Should throw 403 when order does not belong to user")
    void getTransactionsByOrder_accessDenied_shouldThrow403() {
        order.setUserId(UUID.randomUUID());

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> transactionService.getTransactionsByOrder(clientId, orderId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("ACCESS DENIED"));
    }
}