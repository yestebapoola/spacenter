package com.spacentra.backend.controller;

import com.spacentra.backend.dto.BookingRequest;
import com.spacentra.backend.dto.BookingResponse;
import com.spacentra.backend.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/direct")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<BookingResponse> createDirectBooking(
            @Valid @RequestBody BookingRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        BookingResponse response = bookingService.createDirectBooking(request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/inquiry/{inquiryId}")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<BookingResponse> createBookingFromInquiry(
            @org.springframework.web.bind.annotation.PathVariable String inquiryId,
            @Valid @RequestBody BookingRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        BookingResponse response = bookingService.createBookingFromInquiry(inquiryId, request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
    
    @org.springframework.web.bind.annotation.GetMapping("/{id}")
    public ResponseEntity<BookingResponse> getBooking(@org.springframework.web.bind.annotation.PathVariable String id) {
        return ResponseEntity.ok(bookingService.getBookingById(id));
    }

    @org.springframework.web.bind.annotation.GetMapping("/my-bookings")
    public ResponseEntity<java.util.List<BookingResponse>> getMyBookings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(bookingService.getMyBookings(userDetails.getUsername()));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/notice")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<BookingResponse> updateNotice(
            @org.springframework.web.bind.annotation.PathVariable String id,
            @RequestBody java.util.Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        java.time.LocalDate date = java.time.LocalDate.parse(body.get("noticeDate"));
        return ResponseEntity.ok(bookingService.updateNotice(id, date, userDetails.getUsername()));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/auto-renew")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<BookingResponse> toggleAutoRenew(
            @org.springframework.web.bind.annotation.PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(bookingService.toggleAutoRenew(id, userDetails.getUsername()));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<Void> cancelBooking(
            @org.springframework.web.bind.annotation.PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        bookingService.cancelBooking(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/confirm-payment")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<BookingResponse> confirmPayment(
            @org.springframework.web.bind.annotation.PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        BookingResponse response = bookingService.confirmPayment(id, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
}
