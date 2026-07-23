package com.spacentra.backend.controller;

import com.spacentra.backend.service.BookingJobService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final BookingJobService bookingJobService;

    @PostMapping("/trigger-booking-job")
    @PreAuthorize("hasRole('OWNER')") // Using OWNER since ADMIN doesn't exist yet
    public ResponseEntity<String> triggerBookingJobs() {
        bookingJobService.runDailyBookingJobs();
        return ResponseEntity.ok("Daily booking jobs executed successfully.");
    }
}
