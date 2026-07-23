package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Booking;
import com.spacentra.backend.entity.BookingStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface BookingRepository extends MongoRepository<Booking, String> {
    List<Booking> findByStartupId(String startupId);
    List<Booking> findBySpaceId(String spaceId);
    
    List<Booking> findByEndDateBeforeAndStatusNot(LocalDate date, BookingStatus status);
    
    List<Booking> findByEndDateLessThanEqualAndAutoRenewAndStatus(LocalDate date, Boolean autoRenew, BookingStatus status);
}
