package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Order;
import org.paybridge.domain.OrderItem;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    public Order findById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Order> findByUserId(Long userId) {
        return orderRepository.findByUserIdWithItems(userId);
    }

    @Transactional
    public Order create(Long userId, OrderRequest request) {
        User user = userService.findById(userId);

        int totalAmount = request.getItems().stream()
                .mapToInt(item -> item.getQuantity() * item.getUnitPrice())
                .sum();

        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PENDING)
                .totalAmount(totalAmount)
                .shippingAddress(request.getShippingAddress())
                .build();

        request.getItems().stream()
                .map(item -> OrderItem.builder()
                        .order(order)
                        .productId(item.getProductId())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .subtotal(item.getQuantity() * item.getUnitPrice())
                        .build())
                .forEach(order::addItem);

        Order saved = orderRepository.save(order);
        log.info("Order created orderId={} userId={} totalAmount={}", saved.getId(), userId, totalAmount);
        return saved;
    }

    @Transactional
    public void confirm(Long orderId) {
        Order order = findById(orderId);
        order.confirm();
        log.info("Order confirmed orderId={}", orderId);
    }

    @Transactional
    public void confirmByUser(Long userId, Long orderId) {
        Order order = findByIdWithUser(orderId);
        verifyOwnership(order, userId);
        order.confirm();
        log.info("Order confirmed orderId={} userId={}", orderId, userId);
    }

    @Transactional
    public void cancel(Long orderId) {
        Order order = findById(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_CANCELLED);
        }
        order.cancel();
        log.info("Order cancelled orderId={}", orderId);
    }

    @Transactional
    public void cancelByUser(Long userId, Long orderId) {
        Order order = findByIdWithUser(orderId);
        verifyOwnership(order, userId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_CANCELLED);
        }
        order.cancel();
        log.info("Order cancelled orderId={} userId={}", orderId, userId);
    }

    @Transactional(readOnly = true)
    public Order findByIdWithUser(Long orderId) {
        return orderRepository.findByIdWithUser(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Order findByIdWithOwnershipCheck(Long userId, Long orderId) {
        Order order = orderRepository.findByIdWithDetails(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        verifyOwnership(order, userId);
        return order;
    }

    private void verifyOwnership(Order order, Long userId) {
        if (!order.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }
}
