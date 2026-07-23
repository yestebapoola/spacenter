package com.spacentra.backend.service;

import com.spacentra.backend.dto.BookingMapper;
import com.spacentra.backend.dto.BookingRequest;
import com.spacentra.backend.dto.BookingResponse;
import com.spacentra.backend.entity.Booking;
import com.spacentra.backend.entity.BookingStatus;
import com.spacentra.backend.entity.PriceSource;
import com.spacentra.backend.entity.Space;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.repository.BookingRepository;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.UserRepository;
import com.spacentra.backend.repository.InquiryRepository;
import com.spacentra.backend.entity.Inquiry;
import com.spacentra.backend.entity.InquiryStatus;
import com.spacentra.backend.event.NotificationEvent;
import com.spacentra.backend.entity.NotificationType;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final InquiryRepository inquiryRepository;
    private final BookingMapper bookingMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailService emailService;

    @Transactional
    public BookingResponse createDirectBooking(BookingRequest request, String startupEmail) {
        User startup = userRepository.findByEmail(startupEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Startup not found"));

        Space space = spaceRepository.findById(request.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        // Atomically check and reserve seats
        boolean reserved = spaceRepository.reserveSeats(space.getId(), request.getSeatsBooked());
        if (!reserved) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough available seats to fulfill this booking.");
        }

        // Create booking record
        Booking booking = bookingMapper.toEntity(request);
        booking.setStartupId(startup.getId());
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setPriceSource(PriceSource.DIRECT);
        
        // Auto-renew defaults to true if not provided
        if (booking.getAutoRenew() == null) {
            booking.setAutoRenew(true);
        }

        Booking savedBooking = bookingRepository.save(booking);

        log.info("Direct booking created successfully. ID: {}, Space: {}, Seats: {}. Notifying Owner: {}", 
                savedBooking.getId(), space.getId(), savedBooking.getSeatsBooked(), space.getOwnerId());
                
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(space.getOwnerId())
                .type(NotificationType.BOOKING_CREATED)
                .message(String.format("New booking created for space %s by startup %s", space.getName(), startup.getName()))
                .build());

        // Send Notification to Customer
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(startup.getId())
                .type(NotificationType.BOOKING_CREATED)
                .message(String.format("Hello %s,\n\nYou have successfully booked %s.\nYour booking ID is %s.\n\nThank you for choosing Spacentra!", startup.getName(), space.getName(), savedBooking.getId()))
                .build());

        // Send Notification to Owner
        userRepository.findById(space.getOwnerId()).ifPresent(owner -> {
            String ownerMsg = String.format("Hello %s,\n\nA new booking has been made for your space '%s' by %s.\nBooking ID: %s.\n\nPlease check your dashboard for details.", owner.getName(), space.getName(), startup.getName(), savedBooking.getId());
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(owner.getId())
                    .type(NotificationType.BOOKING_CREATED)
                    .message(ownerMsg)
                    .build());
                    
            String html = "<h2>New Booking!</h2>" +
                          "<p>Your space <strong>" + space.getName() + "</strong> was just booked by " + startup.getName() + ".</p>" +
                          "<p>Booking ID: " + savedBooking.getId() + "</p>";
            emailService.sendHtmlEmail(owner.getEmail(), "New Booking on Spacentra", html);
        });

        // Send Email to Customer
        String startupHtml = "<h2>Booking Confirmed!</h2>" +
                             "<p>Hello " + startup.getName() + ",</p>" +
                             "<p>You have successfully booked <strong>" + space.getName() + "</strong>.</p>" +
                             "<p>Your booking ID is " + savedBooking.getId() + "</p>";
        emailService.sendHtmlEmail(startup.getEmail(), "Spacentra Booking Confirmation", startupHtml);

        return bookingMapper.toDto(savedBooking);
    }
    
    public BookingResponse getBookingById(String id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        return bookingMapper.toDto(booking);
    }

    @Transactional
    public BookingResponse createBookingFromInquiry(String inquiryId, BookingRequest request, String startupEmail) {
        User startup = userRepository.findByEmail(startupEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Startup not found"));

        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));

        if (!inquiry.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This inquiry does not belong to you");
        }

        if (inquiry.getStatus() != InquiryStatus.AI_ACCEPTED && inquiry.getStatus() != InquiryStatus.OWNER_ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inquiry must be AI_ACCEPTED or OWNER_ACCEPTED to book");
        }

        Space space = spaceRepository.findById(inquiry.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        boolean reserved = spaceRepository.reserveSeats(space.getId(), request.getSeatsBooked());
        if (!reserved) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough available seats to fulfill this booking.");
        }

        Booking booking = bookingMapper.toEntity(request);
        booking.setStartupId(startup.getId());
        booking.setSpaceId(space.getId());
        booking.setInquiryId(inquiry.getId());
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setPriceSource(PriceSource.NEGOTIATED);

        if (booking.getAutoRenew() == null) {
            booking.setAutoRenew(true);
        }

        Booking savedBooking = bookingRepository.save(booking);

        log.info("Negotiated booking created successfully. ID: {}, Inquiry: {}. Notifying Owner.", 
                savedBooking.getId(), inquiry.getId());
        
        // Send Notification to Customer
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(startup.getId())
                .type(NotificationType.BOOKING_CREATED)
                .message(String.format("Hello %s,\n\nYou have successfully booked %s at the negotiated rate.\nYour booking ID is %s.\n\nThank you for choosing Spacentra!", startup.getName(), space.getName(), savedBooking.getId()))
                .build());

        // Send Notification to Owner
        userRepository.findById(space.getOwnerId()).ifPresent(owner -> {
            String ownerMsg = String.format("Hello %s,\n\nA new booking has been made for your space '%s' by %s at the negotiated rate.\nBooking ID: %s.\n\nPlease check your dashboard for details.", owner.getName(), space.getName(), startup.getName(), savedBooking.getId());
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(owner.getId())
                    .type(NotificationType.BOOKING_CREATED)
                    .message(ownerMsg)
                    .build());
                    
            String html = "<h2>New Negotiated Booking!</h2>" +
                          "<p>Your space <strong>" + space.getName() + "</strong> was just booked by " + startup.getName() + " at the negotiated rate.</p>" +
                          "<p>Booking ID: " + savedBooking.getId() + "</p>";
            emailService.sendHtmlEmail(owner.getEmail(), "New Negotiated Booking on Spacentra", html);
        });

        // Send Email to Customer
        String startupHtml = "<h2>Negotiated Booking Confirmed!</h2>" +
                             "<p>Hello " + startup.getName() + ",</p>" +
                             "<p>You have successfully booked <strong>" + space.getName() + "</strong> at the negotiated rate.</p>" +
                             "<p>Your booking ID is " + savedBooking.getId() + "</p>";
        emailService.sendHtmlEmail(startup.getEmail(), "Spacentra Negotiated Booking Confirmation", startupHtml);

        return bookingMapper.toDto(savedBooking);
    }

    public java.util.List<BookingResponse> getMyBookings(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        
        if (user.getRole() != null && user.getRole().name().equals("OWNER")) {
            // Get all spaces for this owner
            java.util.List<Space> spaces = spaceRepository.findByOwnerId(user.getId());
            java.util.List<String> spaceIds = spaces.stream().map(Space::getId).toList();
            // Get bookings for these spaces
            return bookingRepository.findAll().stream()
                    .filter(b -> spaceIds.contains(b.getSpaceId()))
                    .map(bookingMapper::toDto)
                    .toList();
        } else if (user.getRole() != null && user.getRole().name().equals("FLOOR_MANAGER")) {
            // Get bookings for their assigned space
            if (user.getSpaceId() == null) {
                return java.util.Collections.emptyList();
            }
            return bookingRepository.findAll().stream()
                    .filter(b -> user.getSpaceId().equals(b.getSpaceId()))
                    .map(bookingMapper::toDto)
                    .toList();
        }
        
        return bookingRepository.findByStartupId(user.getId())
                .stream()
                .map(bookingMapper::toDto)
                .toList();
    }

    @Transactional
    public BookingResponse updateNotice(String bookingId, java.time.LocalDate noticeDate, String email) {
        User startup = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));

        if (!booking.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This booking does not belong to you");
        }

        booking.setNoticeGivenDate(noticeDate);
        Booking saved = bookingRepository.save(booking);

        log.info("Move-out notice given for booking {} by startup {}", bookingId, startup.getEmail());

        Space space = spaceRepository.findById(booking.getSpaceId()).orElse(null);
        if (space != null) {
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(space.getOwnerId())
                    .type(NotificationType.SYSTEM_ALERT)
                    .message(String.format("Startup %s has given move-out notice for booking at %s", startup.getName(), space.getName()))
                    .build());
        }

        return bookingMapper.toDto(saved);
    }

    public BookingResponse toggleAutoRenew(String bookingId, String email) {
        User startup = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));

        if (!booking.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This booking does not belong to you");
        }

        boolean newValue = booking.getAutoRenew() == null || !booking.getAutoRenew();
        booking.setAutoRenew(newValue);
        Booking saved = bookingRepository.save(booking);

        log.info("Auto-renew toggled to {} for booking {} by startup {}", newValue, bookingId, startup.getEmail());
        return bookingMapper.toDto(saved);
    }

    @Transactional
    public void cancelBooking(String bookingId, String email) {
        User startup = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));

        if (!booking.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This booking does not belong to you");
        }

        // Release seats
        spaceRepository.releaseSeats(booking.getSpaceId(), booking.getSeatsBooked());
        
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        
        log.info("Booking {} cancelled by startup {}", bookingId, startup.getEmail());

        Space space = spaceRepository.findById(booking.getSpaceId()).orElse(null);
        if (space != null) {
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(space.getOwnerId())
                    .type(NotificationType.SYSTEM_ALERT)
                    .message(String.format("Startup %s has cancelled their booking at %s", startup.getName(), space.getName()))
                    .build());
        }
    }

    @Transactional
    public BookingResponse confirmPayment(String bookingId, String email) {
        User startup = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));

        if (!booking.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This booking does not belong to you");
        }

        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            booking.setStatus(BookingStatus.ACTIVE);
            bookingRepository.save(booking);
            log.info("Payment confirmed for booking {}. Status updated to ACTIVE.", bookingId);

            Space space = spaceRepository.findById(booking.getSpaceId()).orElse(null);
            if (space != null) {
                eventPublisher.publishEvent(NotificationEvent.builder()
                        .userId(space.getOwnerId())
                        .type(NotificationType.SYSTEM_ALERT)
                        .message(String.format("Payment received from %s for %s. Booking is now ACTIVE.", startup.getName(), space.getName()))
                        .build());
            }
        }
        return bookingMapper.toDto(booking);
    }
}
