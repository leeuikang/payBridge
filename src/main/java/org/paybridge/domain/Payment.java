package org.paybridge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.paybridge.domain.constant.PaymentStatus;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_method_id", nullable = false)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    private int amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(length = 200)
    private String gatewayPaymentKey;

    /** PG가 확정한 canonical 거래ID. 표시/대사(reconciliation) 전용이며 취소 요청에는 사용하지 않는다. */
    @Column(length = 200)
    private String gatewayTransactionId;

    private LocalDateTime paidAt;

    public void complete() {
        this.status = PaymentStatus.COMPLETED;
        this.paidAt = LocalDateTime.now();
    }

    /**
     * PG 승인 성공 시 게이트웨이 식별자를 반영한다.
     * cancelReferenceId는 이후 cancel() 호출에 그대로 쓰이므로 PG사가 요구하는 값과 달라지지 않는 경우에만 갱신한다
     * (예: NaverPay/PaycoPay는 canonical 거래ID와 취소용 식별자가 다르므로 원본 값을 그대로 유지).
     */
    public void recordGatewaySuccess(String cancelReferenceId, String gatewayTransactionId) {
        if (cancelReferenceId != null) {
            this.gatewayPaymentKey = cancelReferenceId;
        }
        this.gatewayTransactionId = gatewayTransactionId;
    }

    public void fail() {
        this.status = PaymentStatus.FAILED;
    }

    public void cancel() {
        this.status = PaymentStatus.CANCELLED;
    }

    public void requestRefund() {
        this.status = PaymentStatus.REFUND_REQUESTED;
    }

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
