package com.spacentra.backend.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
public class BookingRequest {
    
    @NotBlank(message = "Space ID is required")
    private String spaceId;
    
    @NotNull(message = "Seats booked cannot be null")
    @Min(value = 1, message = "Must book at least 1 seat")
    private Integer seatsBooked;
    
    @NotNull(message = "Start date is required")
    @FutureOrPresent(message = "Start date cannot be in the past")
    private LocalDate startDate;
    
    private LocalDate endDate;
    
    private Boolean autoRenew = true;
    
    private String paymentMethod;
    private LocalDate payLaterDate;
    private String bookedRoom;
}
