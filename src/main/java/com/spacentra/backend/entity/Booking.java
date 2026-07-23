package com.spacentra.backend.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@Document(collection = "bookings")
public class Booking {
    
    @Id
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
