package org.paybridge.gateway;

import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;

public interface PaymentGateway {

    PaymentGatewayResult charge(Payment payment);

    PaymentGatewayResult cancel(Payment payment);

    boolean supports(PaymentGatewayProvider provider);
}
