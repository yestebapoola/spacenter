package com.spacentra.backend.service;

import com.spacentra.backend.entity.Booking;
import com.spacentra.backend.entity.BookingStatus;
import com.spacentra.backend.entity.Space;
import com.spacentra.backend.repository.BookingRepository;
import com.spacentra.backend.repository.SpaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingJobService {

    private final BookingRepository bookingRepository;
    private final SpaceRepository spaceRepository;

    @Scheduled(cron = "0 0 0 * * ?") // Run at midnight every day
    public void runDailyBookingJobs() {
        log.info("Starting daily booking jobs...");
        processSeatReleases();
        processAutoRenewals();
        processNoticePeriods();
        log.info("Finished daily booking jobs.");
    }

    @Transactional
    public void processSeatReleases() {
        LocalDate today = LocalDate.now();
        List<Booking> expiredBookings = bookingRepository.findByEndDateBeforeAndStatusNot(today, BookingStatus.ENDED);

        for (Booking booking : expiredBookings) {
            log.info("Releasing seats for booking {}", booking.getId());
            
            // Release seats in Space
            spaceRepository.findById(booking.getSpaceId()).ifPresent(space -> {
                int seats = booking.getSeatsBooked() != null ? booking.getSeatsBooked() : 0;
                space.setOccupiedCapacity(Math.max(0, space.getOccupiedCapacity() - seats));
                space.setAvailableSeats(space.getAvailableSeats() + seats);
                spaceRepository.save(space);
            });

            // Update Booking
            booking.setStatus(BookingStatus.ENDED);
            bookingRepository.save(booking);
        }
    }

    @Transactional
    public void processAutoRenewals() {
        LocalDate threshold = LocalDate.now().plusDays(30);
        List<Booking> renewingBookings = bookingRepository.findByEndDateLessThanEqualAndAutoRenewAndStatus(
                threshold, true, BookingStatus.ACTIVE);

        for (Booking booking : renewingBookings) {
            log.info("Auto-renewing booking {}", booking.getId());
            
            // Extend by 6 months
            booking.setEndDate(booking.getEndDate().plusMonths(6));
            bookingRepository.save(booking);
        }
    }

    @Transactional
    public void processNoticePeriods() {
        LocalDate threshold = LocalDate.now().plusDays(30);
        List<Booking> noticeBookings = bookingRepository.findByEndDateLessThanEqualAndAutoRenewAndStatus(
                threshold, false, BookingStatus.ACTIVE);

        for (Booking booking : noticeBookings) {
            log.info("Moving booking {} to NOTICE_PERIOD", booking.getId());
            
            booking.setStatus(BookingStatus.NOTICE_PERIOD);
            booking.setNoticeGivenDate(LocalDate.now());
            bookingRepository.save(booking);
        }
    }
}
