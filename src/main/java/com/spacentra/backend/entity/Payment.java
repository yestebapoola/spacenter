package com.spacentra.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "payments")
public class Payment {
    
    @Id
    private String id;
    
    private String bookingId;
    
    private Double amount;
    
    private String currency; // e.g., INR, USD
    
    private PaymentMethod method; // CARD, UPI, APPLE_PAY
    
    private String gatewayOrderId;
    
    private String gatewayPaymentId;
    
    private PaymentStatus status;
    
    @CreatedDate
    private LocalDateTime createdAt;
}
