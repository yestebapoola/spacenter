package com.spacentra.backend.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import com.spacentra.backend.dto.PaymentOrderRequest;
import com.spacentra.backend.dto.PaymentOrderResponse;
import com.spacentra.backend.dto.PaymentVerifyRequest;
import com.spacentra.backend.entity.*;
import com.spacentra.backend.repository.BookingRepository;
import com.spacentra.backend.repository.PaymentRepository;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.InquiryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final SpaceRepository spaceRepository;
    private final InquiryRepository inquiryRepository;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    private RazorpayClient razorpayClient;

    @PostConstruct
    public void init() {
        try {
            this.razorpayClient = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
        } catch (Exception e) {
            log.error("Failed to initialize Razorpay Client", e);
        }
    }

    public PaymentOrderResponse createOrder(PaymentOrderRequest request, String startupEmail) {
        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));

        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Booking is not in PENDING_PAYMENT state");
        }

        Space space = spaceRepository.findById(booking.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        double amount = 0;
        if (booking.getPriceSource() == PriceSource.NEGOTIATED) {
            com.spacentra.backend.entity.Inquiry inquiry = booking.getInquiryId() != null ? 
                inquiryRepository.findById(booking.getInquiryId()).orElse(null) : null;
            if (inquiry != null && inquiry.getCurrentProposedPrice() != null) {
                amount = inquiry.getCurrentProposedPrice() * booking.getSeatsBooked();
            } else {
                amount = space.getRatePerMonth() * booking.getSeatsBooked();
            }
        } else {
            amount = space.getRatePerMonth() * booking.getSeatsBooked();
        }
        int amountInPaise = (int) (amount * 100);

        try {
            String gatewayOrderId;
            if ("rzp_test_mockkey".equals(razorpayKeyId)) {
                // Mock order creation for testing
                gatewayOrderId = "order_mock_" + System.currentTimeMillis();
            } else {
                JSONObject orderRequest = new JSONObject();
                orderRequest.put("amount", amountInPaise);
                orderRequest.put("currency", "INR");
                orderRequest.put("receipt", "txn_" + booking.getId());

                Order order = razorpayClient.orders.create(orderRequest);
                gatewayOrderId = order.get("id");
            }

            Payment payment = Payment.builder()
                    .bookingId(booking.getId())
                    .amount(amount)
                    .currency("INR")
                    .gatewayOrderId(gatewayOrderId)
                    .status(PaymentStatus.CREATED)
                    .createdAt(LocalDateTime.now())
                    .build();

            paymentRepository.save(payment);

            return PaymentOrderResponse.builder()
                    .id(payment.getId())
                    .gatewayOrderId(payment.getGatewayOrderId())
                    .amount(payment.getAmount())
                    .currency(payment.getCurrency())
                    .status(payment.getStatus().name())
                    .build();

        } catch (Exception e) {
            log.error("Error creating Razorpay order", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Payment gateway error");
        }
    }

    public void verifyPayment(PaymentVerifyRequest request) {
        try {
            if ("rzp_test_mockkey".equals(razorpayKeyId)) {
                // Skip verification for mock testing
            } else {
                JSONObject options = new JSONObject();
                options.put("razorpay_order_id", request.getGatewayOrderId());
                options.put("razorpay_payment_id", request.getGatewayPaymentId());
                options.put("razorpay_signature", request.getSignature());

                boolean isValid = Utils.verifyPaymentSignature(options, razorpayKeySecret);

                if (!isValid) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment signature");
                }
            }

            Payment payment = paymentRepository.findByGatewayOrderId(request.getGatewayOrderId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found"));

            payment.setGatewayPaymentId(request.getGatewayPaymentId());
            payment.setStatus(PaymentStatus.PAID);
            
            if (request.getMethod() != null) {
                try {
                    payment.setMethod(PaymentMethod.valueOf(request.getMethod().toUpperCase()));
                } catch (IllegalArgumentException e) {
                    log.warn("Unknown payment method: {}", request.getMethod());
                }
            }
            
            paymentRepository.save(payment);

            // Update Booking Status
            Booking booking = bookingRepository.findById(payment.getBookingId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
            booking.setStatus(BookingStatus.ACTIVE);
            bookingRepository.save(booking);

            log.info("Payment verified successfully for booking {}", booking.getId());

        } catch (Exception e) {
            log.error("Error verifying payment", e);
            if (e instanceof ResponseStatusException) {
                throw (ResponseStatusException) e;
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Signature verification failed");
        }
    }
    
    public void handleWebhook(String payload, String signature) {
        try {
            if ("rzp_test_mockkey".equals(razorpayKeyId)) {
                // Skip webhook verification for mock testing
            } else {
                boolean isValid = Utils.verifyWebhookSignature(payload, signature, razorpayKeySecret);
                if (!isValid) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook signature");
                }
            }
            
            JSONObject jsonPayload = new JSONObject(payload);
            String event = jsonPayload.getString("event");
            
            if ("payment.captured".equals(event)) {
                JSONObject paymentEntity = jsonPayload.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
                String orderId = paymentEntity.getString("order_id");
                String paymentId = paymentEntity.getString("id");
                
                Payment payment = paymentRepository.findByGatewayOrderId(orderId).orElse(null);
                if (payment != null && payment.getStatus() != PaymentStatus.PAID) {
                    payment.setStatus(PaymentStatus.PAID);
                    payment.setGatewayPaymentId(paymentId);
                    paymentRepository.save(payment);
                    
                    Booking booking = bookingRepository.findById(payment.getBookingId()).orElse(null);
                    if (booking != null && booking.getStatus() != BookingStatus.ACTIVE) {
                        booking.setStatus(BookingStatus.ACTIVE);
                        bookingRepository.save(booking);
                        log.info("Webhook processed: Payment captured for booking {}", booking.getId());
                    }
                }
            } else if ("payment.failed".equals(event)) {
                JSONObject paymentEntity = jsonPayload.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
                String orderId = paymentEntity.getString("order_id");
                Payment payment = paymentRepository.findByGatewayOrderId(orderId).orElse(null);
                if (payment != null) {
                    payment.setStatus(PaymentStatus.FAILED);
                    paymentRepository.save(payment);
                }
            }
        } catch (Exception e) {
            log.error("Webhook processing error", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Webhook processing failed");
        }
    }
}
