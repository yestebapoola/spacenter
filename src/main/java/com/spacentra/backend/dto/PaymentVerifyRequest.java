package com.spacentra.backend.dto;

import lombok.Data;

@Data
public class PaymentVerifyRequest {
    private String gatewayOrderId;
    private String gatewayPaymentId;
    private String signature;
    private String method; // e.g., CARD, UPI, APPLE_PAY
}
