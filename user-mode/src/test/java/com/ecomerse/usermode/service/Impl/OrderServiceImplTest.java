package com.ecomerse.usermode.service.Impl;

import com.ecomerse.usermode.dto.orderdto.*;
import com.ecomerse.usermode.entity.*;
import com.ecomerse.usermode.repository.AccountRepository;
import com.ecomerse.usermode.repository.CartRepository;
import com.ecomerse.usermode.repository.OrderRepository;
import com.ecomerse.usermode.repository.ProductRepository;
import com.ecomerse.usermode.status.CartStatus;
import com.ecomerse.usermode.status.OrderPaymentStatus;
import com.ecomerse.usermode.status.OrderStatus;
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
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    private UUID clientId;
    private UUID userId;
    private UUID productId;
    private UUID orderId;
    private Long cartId;

    private UserAccount userAccount;
    private Cart cart;
    private Product product;
    private Order order;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(orderRepository, productRepository, cartRepository, accountRepository);

        clientId = UUID.randomUUID();
        userId = UUID.randomUUID();
        productId = UUID.randomUUID();
        orderId = UUID.randomUUID();
        cartId = 100L;

        userAccount = new UserAccount(clientId, "Test User", "test@example.com", "01700000000");
        userAccount.setClientId(clientId);
        userAccount.setUserId(userId);

        product = new Product();
        product.setProductId(productId);
        product.setProductName("Test Product");
        product.setProductPrice(new BigDecimal("100.00"));

        cart = new Cart();
        cart.setCartId(cartId);
        cart.setUserId(userId);
        cart.setCartItems(new ArrayList<>());
        cart.setTotalValue(BigDecimal.ZERO);

        order = new Order(cartId, userId);
        order.setOrderId(orderId);
        order.setStatus(OrderStatus.NOT_CONFIRMED);
        order.setOrderPaymentStatus(OrderPaymentStatus.ORDER_NOT_CONFIRMED);
        order.setOrderItems(new ArrayList<>());
        order.setValue(BigDecimal.ZERO);
    }


    @Test
    @DisplayName("Should create order successfully from non-empty cart")
    void createOrder_success() {
        CartItem cartItem = new CartItem(cart, product, 2);
        cart.getCartItems().add(cartItem);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(orderRepository.findByUserIdAndStatus(userId, OrderStatus.NOT_CONFIRMED)).thenReturn(Optional.empty());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateOrderResponse response = orderService.createOrder(clientId);

        assertNotNull(response);
        assertEquals("Order created Successfully", response.message());
        assertEquals(OrderStatus.NOT_CONFIRMED, response.status());
        assertEquals(new BigDecimal("200.00"), response.value());
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    @DisplayName("Should throw 404 when cart is not found")
    void createOrder_cartNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.createOrder(clientId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Cart not found"));
    }

    @Test
    @DisplayName("Should throw 400 when cart is empty")
    void createOrder_emptyCart_shouldThrow400() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.createOrder(clientId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Order cannot be created from empty cart"));
    }

    @Test
    @DisplayName("Should throw 409 when an unconfirmed order already exists")
    void createOrder_orderAlreadyExists_shouldThrow409() {
        CartItem cartItem = new CartItem(cart, product, 1);
        cart.getCartItems().add(cartItem);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        // This one allocates an unconfirmed order to the client
        when(orderRepository.findByUserIdAndStatus(userId, OrderStatus.NOT_CONFIRMED))
                .thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.createOrder(clientId));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Order already exists"));
    }


    @Test
    @DisplayName("Should confirm order successfully")
    void confirmOrder_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        ConfirmOrderResponse response = orderService.confirmOrder(clientId, orderId);

        assertNotNull(response);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(OrderPaymentStatus.PENDING_PAYMENT, order.getOrderPaymentStatus());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 404 when order is not found")
    void confirmOrder_orderNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.confirmOrder(clientId, orderId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Order not found"));
    }

    @Test
    @DisplayName("Should throw 400 when order is already confirmed")
    void confirmOrder_alreadyConfirmed_shouldThrow400() {
        order.setStatus(OrderStatus.CONFIRMED);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.confirmOrder(clientId, orderId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("cannot be modified"));
    }


    @Test
    @DisplayName("Should cancel order successfully")
    void cancelOrder_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        CancelOrderResponse response = orderService.cancelOrder(clientId, orderId);

        assertNotNull(response);
        assertEquals(OrderStatus.CANCELED, order.getStatus());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 400 when trying to cancel a confirmed order")
    void cancelOrder_confirmedOrder_shouldThrow400() {
        order.setStatus(OrderStatus.CONFIRMED);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.cancelOrder(clientId, orderId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("cannot be modified"));
    }


    @Test
    @DisplayName("Should add a new item to order")
    void addItemToOrder_newItem_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        AddItemToOrderResponse response = orderService.addItemToOrder(clientId, orderId, productId, 3);

        assertNotNull(response);
        assertEquals(1, order.getOrderItems().size());
        assertEquals(3, order.getOrderItems().get(0).getQuantity());
        assertEquals(new BigDecimal("300.00"), order.getValue());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should increase quantity of existing item in order")
    void addItemToOrder_existingItem_shouldIncreaseQuantity() {
        OrderItem existing = new OrderItem(order, productId, "Test Product", new BigDecimal("100.00"), 2);
        order.getOrderItems().add(existing);
        order.recalculateValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.addItemToOrder(clientId, orderId, productId, 3);

        assertEquals(1, order.getOrderItems().size());
        assertEquals(5, existing.getQuantity());
        assertEquals(new BigDecimal("500.00"), order.getValue());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 404 when product not found while adding to order")
    void addItemToOrder_productNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(productRepository.findById(productId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.addItemToOrder(clientId, orderId, productId, 2));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Product not found"));
    }

    @Test
    @DisplayName("Should throw 400 when order is not in NOT_CONFIRMED status")
    void addItemToOrder_orderNotModifiable_shouldThrow400() {
        order.setStatus(OrderStatus.CONFIRMED);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.addItemToOrder(clientId, orderId, productId, 1));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("cannot be modified"));
    }


    @Test
    @DisplayName("Should remove item completely when quantity reaches zero")
    void removeItemFromOrder_removeCompletely_success() {
        OrderItem item = new OrderItem(order, productId, "Test Product", new BigDecimal("100.00"), 3);
        order.getOrderItems().add(item);
        order.recalculateValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.removeItemFromOrder(clientId, orderId, productId, 3);

        assertTrue(order.getOrderItems().isEmpty());
        assertEquals(BigDecimal.ZERO, order.getValue());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should decrease quantity of item in order")
    void removeItemFromOrder_partialRemove_success() {
        OrderItem item = new OrderItem(order, productId, "Test Product", new BigDecimal("100.00"), 5);
        order.getOrderItems().add(item);
        order.recalculateValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.removeItemFromOrder(clientId, orderId, productId, 2);

        assertEquals(1, order.getOrderItems().size());
        assertEquals(3, item.getQuantity());
        assertEquals(new BigDecimal("300.00"), order.getValue());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 400 when resulting quantity would be negative")
    void removeItemFromOrder_negativeQuantity_shouldThrow400() {
        OrderItem item = new OrderItem(order, productId, "Test Product", new BigDecimal("100.00"), 2);
        order.getOrderItems().add(item);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.removeItemFromOrder(clientId, orderId, productId, 5));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Quantity cannot be less than 0"));
    }

    @Test
    @DisplayName("Should throw 404 when product is not in the order")
    void removeItemFromOrder_itemNotFound_shouldThrow404() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.removeItemFromOrder(clientId, orderId, productId, 1));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Product not found in the Order"));
    }


    @Test
    @DisplayName("Should clear all items from order")
    void clearOrder_success() {
        OrderItem item = new OrderItem(order, productId, "Test Product", new BigDecimal("100.00"), 2);
        order.getOrderItems().add(item);
        order.recalculateValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        ClearOrderResponse response = orderService.clearOrder(clientId, orderId);

        assertNotNull(response);
        assertTrue(order.getOrderItems().isEmpty());
        assertEquals(BigDecimal.ZERO, order.getValue());
        verify(orderRepository).save(order);
    }

    @Test
    @DisplayName("Should throw 400 when trying to clear a confirmed order")
    void clearOrder_notModifiable_shouldThrow400() {
        order.setStatus(OrderStatus.CONFIRMED);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(orderRepository.findByOrderIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.clearOrder(clientId, orderId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("cannot be modified"));
    }
}