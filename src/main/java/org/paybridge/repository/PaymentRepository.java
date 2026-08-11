package org.paybridge.repository;

import org.paybridge.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    @Query("SELECT p FROM Payment p JOIN FETCH p.paymentMethod pm JOIN FETCH pm.user WHERE p.id = :id")
    Optional<Payment> findByIdWithUser(@Param("id") Long id);
}
