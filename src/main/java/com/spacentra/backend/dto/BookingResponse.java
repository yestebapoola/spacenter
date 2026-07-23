package com.spacentra.backend.dto;

import com.spacentra.backend.entity.BookingStatus;
import com.spacentra.backend.entity.PriceSource;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
public class BookingResponse {
    
    private String id;
    private String spaceId;
    private String startupId;
    private String inquiryId;
    
    private Integer seatsBooked;
    
    private LocalDate startDate;
    private LocalDate endDate;
    private Boolean autoRenew;
    private LocalDate noticeGivenDate;
    
    private BookingStatus status;
    private PriceSource priceSource;
    private String paymentMethod;
    private LocalDate payLaterDate;
    private String bookedRoom;
}
