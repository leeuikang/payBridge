package org.paybridge.repository;

import org.paybridge.domain.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {

    List<PaymentMethod> findByUserId(Long userId);

    @Modifying
    @Query("UPDATE PaymentMethod pm SET pm.isDefault = false WHERE pm.user.id = :userId")
    void clearDefaultByUserId(@Param("userId") Long userId);

    @Query("SELECT pm FROM PaymentMethod pm JOIN FETCH pm.user WHERE pm.id = :id")
    Optional<PaymentMethod> findByIdWithUser(@Param("id") Long id);
}
