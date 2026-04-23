package org.paybridge.repository;

import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    List<Payment> findByStatus(PaymentStatus status);

    @Query("SELECT p FROM Payment p JOIN FETCH p.paymentMethod WHERE p.id = :id")
    Optional<Payment> findByIdWithPaymentMethod(@Param("id") Long id);

    @Query("SELECT p FROM Payment p JOIN FETCH p.paymentMethod pm JOIN FETCH pm.user WHERE p.id = :id")
    Optional<Payment> findByIdWithUser(@Param("id") Long id);
}
