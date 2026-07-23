package com.spacentra.backend.controller;

import com.spacentra.backend.dto.PaymentOrderRequest;
import com.spacentra.backend.dto.PaymentOrderResponse;
import com.spacentra.backend.dto.PaymentVerifyRequest;
import com.spacentra.backend.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create-order")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<PaymentOrderResponse> createOrder(
            @RequestBody PaymentOrderRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(paymentService.createOrder(request, userDetails.getUsername()));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<String> verifyPayment(@RequestBody PaymentVerifyRequest request) {
        paymentService.verifyPayment(request);
        return ResponseEntity.ok("Payment verified successfully");
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Razorpay-Signature") String signature) {
        paymentService.handleWebhook(payload, signature);
        return ResponseEntity.ok("Webhook processed");
    }
}
