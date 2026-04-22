package org.paybridge.repository;

import org.paybridge.domain.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {

    List<PaymentMethod> findByUserId(Long userId);

    Optional<PaymentMethod> findByUserIdAndIsDefault(Long userId, Boolean isDefault);

    @Query("SELECT pm FROM PaymentMethod pm JOIN FETCH pm.user WHERE pm.id = :id")
    Optional<PaymentMethod> findByIdWithUser(@Param("id") Long id);
}
