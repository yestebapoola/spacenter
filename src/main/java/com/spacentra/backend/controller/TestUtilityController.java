package com.spacentra.backend.controller;

import com.spacentra.backend.entity.Booking;
import com.spacentra.backend.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/test-utils")
@RequiredArgsConstructor
public class TestUtilityController {

    private final BookingRepository bookingRepository;

    @PutMapping("/bookings/{id}/dates")
    public ResponseEntity<Booking> updateBookingDates(
            @PathVariable String id,
            @RequestParam String endDate,
            @RequestParam(required = false) Boolean autoRenew) {
        
        Booking booking = bookingRepository.findById(id).orElseThrow();
        booking.setEndDate(LocalDate.parse(endDate));
        if (autoRenew != null) {
            booking.setAutoRenew(autoRenew);
        }
        return ResponseEntity.ok(bookingRepository.save(booking));
    }
}
