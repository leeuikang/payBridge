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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    public Page<Order> findByUserId(Long userId, Pageable pageable) {
        Page<Order> page = orderRepository.findByUserId(userId, pageable);
        List<Long> ids = page.getContent().stream().map(Order::getId).toList();
        if (ids.isEmpty()) {
            return page;
        }
        // findByUserId(Pageable)로 확정된 ID만 findByIdInWithItems로 재조회 —
        // 컬렉션 fetch join과 페이징을 함께 쓰면 Hibernate가 페이지 전체를 메모리에서 잘라내므로 우회
        Map<Long, Order> ordersWithItems = orderRepository.findByIdInWithItems(ids).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));
        List<Order> content = ids.stream().map(ordersWithItems::get).toList();
        return new PageImpl<>(content, pageable, page.getTotalElements());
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

    /**
     * 결제 취소에 따른 주문 취소 반영. 이미 취소된 주문은 예외 없이 통과한다.
     * <p>
     * 사용자가 직접 요청하는 {@link #cancelByUser}와 달리 이 메서드는 "결제 취소의 후속 반영"이므로
     * 이미 CANCELLED인 상태는 오류가 아니라 목표 상태 달성으로 본다. PG 취소 API 성공 이후 실행되는
     * 트랜잭션에서 호출되기 때문에, 여기서 예외를 던지면 PG는 취소됐는데 DB는 롤백되는 불일치가 발생한다.
     * docs/COMPENSATION.md 참고.
     */
    @Transactional
    public void cancelIfNotCancelled(Long orderId) {
        Order order = findById(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            log.info("Order already cancelled, skipped orderId={}", orderId);
            return;
        }
        order.cancel();
        log.info("Order cancelled orderId={}", orderId);
    }

    /**
     * 웹훅 수신에 따른 주문 확정 반영. 이미 취소된 주문은 되살리지 않고 통과한다.
     * <p>
     * {@link Order#confirm()}은 상태 검증 없이 전이하므로, 취소된 주문에 뒤늦게 도착한 결제 완료
     * 웹훅이 주문을 CONFIRMED로 부활시킬 수 있다. {@link #cancelIfNotCancelled}와 짝을 이루는
     * 멱등 메서드로, 웹훅 경로에서는 이쪽을 사용한다.
     * docs/EXCEPTION_FINDINGS.md E-4 참고.
     */
    @Transactional
    public void confirmIfNotCancelled(Long orderId) {
        Order order = findById(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            log.warn("Order already cancelled, confirm skipped orderId={}", orderId);
            return;
        }
        order.confirm();
        log.info("Order confirmed orderId={}", orderId);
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
