package com.spacentra.backend.service;

import com.spacentra.backend.dto.ComplaintMapper;
import com.spacentra.backend.dto.ComplaintRequest;
import com.spacentra.backend.dto.ComplaintResponse;
import com.spacentra.backend.dto.ComplaintUpdateRequest;
import com.spacentra.backend.entity.ActivityLog;
import com.spacentra.backend.entity.Booking;
import com.spacentra.backend.entity.Complaint;
import com.spacentra.backend.entity.ComplaintStatus;
import com.spacentra.backend.entity.Space;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.repository.BookingRepository;
import com.spacentra.backend.repository.ComplaintRepository;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.UserRepository;
import com.spacentra.backend.event.NotificationEvent;
import com.spacentra.backend.entity.NotificationType;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final BookingRepository bookingRepository;
    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final ComplaintMapper complaintMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailService emailService;

    public ComplaintResponse createComplaint(ComplaintRequest request, String userEmail) {
        User startup = getUserByEmail(userEmail);

        // Validate booking belongs to this startup
        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        
        if (!booking.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only raise complaints for your own bookings.");
        }
        Space space = spaceRepository.findById(request.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Space not found."));
        if (!booking.getSpaceId().equals(space.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Booking does not match the provided Space ID.");
        }

        Complaint complaint = complaintMapper.toEntity(request);
        complaint.setRaisedByStartupId(startup.getId());
        complaint.setStatus(ComplaintStatus.OPEN);
        complaint.setCreatedAt(LocalDateTime.now());
        complaint.setUpdatedAt(LocalDateTime.now());
        
        if (space.getFloorManagerIds() != null && !space.getFloorManagerIds().isEmpty()) {
            complaint.setAssignedFloorManagerId(space.getFloorManagerIds().get(0));
        }

        ActivityLog logEntry = new ActivityLog(
                LocalDateTime.now(),
                startup.getId(),
                "STARTUP",
                "Complaint Raised",
                null
        );
        complaint.getActivityLog().add(logEntry);

        Complaint savedComplaint = complaintRepository.save(complaint);
        
        // Notify Floor Manager if assigned
        if (savedComplaint.getAssignedFloorManagerId() != null) {
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(savedComplaint.getAssignedFloorManagerId())
                    .type(NotificationType.SYSTEM_ALERT)
                    .message(String.format("New complaint assigned to you: %s", savedComplaint.getCategory().name()))
                    .build());
        }
        
        // Notify Owner
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(space.getOwnerId())
                .type(NotificationType.SYSTEM_ALERT)
                .message(String.format("New complaint raised for space %s: %s", space.getName(), savedComplaint.getCategory().name()))
                .build());

        return complaintMapper.toDto(savedComplaint);
    }

    public ComplaintResponse updateComplaint(String id, ComplaintUpdateRequest request, String userEmail) {
        User user = getUserByEmail(userEmail);
        String role = user.getRole().name(); // OWNER or FLOOR_MANAGER

        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found"));
        
        // Basic authorization for Floor Manager
        if (role.equals("FLOOR_MANAGER")) {
            // FM should only be able to update if assigned or managing the space.
            if (complaint.getAssignedFloorManagerId() != null && 
                !complaint.getAssignedFloorManagerId().equals(user.getId()) &&
                (user.getSpaceId() == null || !user.getSpaceId().equals(complaint.getSpaceId()))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This complaint is assigned to another manager.");
            }
        } else if (role.equals("STARTUP")) {
            if (!complaint.getRaisedByStartupId().equals(user.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only update your own complaints.");
            }
            if (request.getStatus() != null && request.getStatus() == ComplaintStatus.RESOLVED && complaint.getStatus() != ComplaintStatus.RESOLVED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A Startup account cannot mark a complaint RESOLVED.");
            }
        }

        // Apply updates
        boolean isUpdated = false;

        if (role.equals("FLOOR_MANAGER") && complaint.getAssignedFloorManagerId() == null) {
            complaint.setAssignedFloorManagerId(user.getId());
            complaint.setAssignedFloorManagerName(user.getName());
            isUpdated = true;
        }

        if (request.getStatus() != null && complaint.getStatus() != request.getStatus()) {
            complaint.setStatus(request.getStatus());
            isUpdated = true;
            complaint.getActivityLog().add(new ActivityLog(
                    LocalDateTime.now(), user.getId(), role, "Status updated to " + request.getStatus(), request.getNote()
            ));
            
            // Notify startup of status change
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(complaint.getRaisedByStartupId())
                    .type(NotificationType.COMPLAINT_STATUS_CHANGED)
                    .message(String.format("Complaint status changed to %s", request.getStatus()))
                    .build());
                    
            // Notify owner of status change
            spaceRepository.findById(complaint.getSpaceId()).ifPresent(space -> {
                eventPublisher.publishEvent(NotificationEvent.builder()
                        .userId(space.getOwnerId())
                        .type(NotificationType.COMPLAINT_STATUS_CHANGED)
                        .message(String.format("Complaint for space %s status changed to %s", space.getName(), request.getStatus()))
                        .build());
            });
        }

        if (request.getAssignedFloorManagerId() != null && 
            !request.getAssignedFloorManagerId().equals(complaint.getAssignedFloorManagerId())) {
            
            User manager = userRepository.findById(request.getAssignedFloorManagerId()).orElse(null);
            if (manager != null) {
                complaint.setAssignedFloorManagerId(manager.getId());
                complaint.setAssignedFloorManagerName(manager.getName());
                
                // Send email to floor manager
                String subject = "New Complaint Assigned: " + complaint.getCategory();
                String body = "Hello " + manager.getName() + ",\n\n"
                            + "A new complaint has been assigned to you.\n"
                            + "Category: " + complaint.getCategory() + "\n"
                            + "Description: " + complaint.getDescription() + "\n\n"
                            + "Please login to the Floor Manager dashboard to view details.\n";
                emailService.sendEmail(manager.getEmail(), subject, body);
                
                isUpdated = true;
                complaint.getActivityLog().add(new ActivityLog(
                        LocalDateTime.now(), user.getId(), role, "Assigned Floor Manager: " + manager.getName(), request.getNote()
                ));
            }
        }
        
        // Handle User Feedback (if role is STARTUP and status is already RESOLVED, or transitioning to it)
        if (request.getResolutionFeedback() != null || request.getResolutionRating() != null) {
            if (request.getResolutionFeedback() != null) {
                complaint.setResolutionFeedback(request.getResolutionFeedback());
            }
            if (request.getResolutionRating() != null) {
                complaint.setResolutionRating(request.getResolutionRating());
            }
            isUpdated = true;
            complaint.getActivityLog().add(new ActivityLog(
                    LocalDateTime.now(), user.getId(), role, "Provided resolution feedback", null
            ));
        }
        
        // If they just left a note without changing status/assignee
        if (!isUpdated && request.getNote() != null) {
            complaint.getActivityLog().add(new ActivityLog(
                    LocalDateTime.now(), user.getId(), role, "Note Added", request.getNote()
            ));
            isUpdated = true;
        }

        if (isUpdated) {
            complaint.setUpdatedAt(LocalDateTime.now());
            complaint = complaintRepository.save(complaint);
        }

        return complaintMapper.toDto(complaint);
    }

    public List<ComplaintResponse> getComplaintsForUser(String userEmail) {
        User user = getUserByEmail(userEmail);
        List<Complaint> complaints;

        switch (user.getRole().name()) {
            case "STARTUP":
                complaints = complaintRepository.findByRaisedByStartupId(user.getId());
                break;
            case "OWNER":
                List<String> ownerSpaceIds = spaceRepository.findByOwnerId(user.getId())
                        .stream().map(Space::getId).collect(Collectors.toList());
                complaints = complaintRepository.findBySpaceIdIn(ownerSpaceIds);
                break;
            case "FLOOR_MANAGER":
                if (user.getSpaceId() != null) {
                    complaints = complaintRepository.findBySpaceId(user.getSpaceId());
                } else {
                    complaints = complaintRepository.findByAssignedFloorManagerId(user.getId());
                }
                break;
            default:
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid role");
        }

        return complaints.stream().map(complaintMapper::toDto).collect(Collectors.toList());
    }

    public ComplaintResponse getComplaintById(String id, String userEmail) {
        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found"));
        // Further role checks can be implemented here if required
        return complaintMapper.toDto(complaint);
    }

    public void deleteComplaint(String id, String userEmail) {
        User user = getUserByEmail(userEmail);
        String role = user.getRole().name();
        
        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found"));

        if (role.equals("STARTUP")) {
            if (!complaint.getRaisedByStartupId().equals(user.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own complaints.");
            }
        }
        
        complaintRepository.deleteById(id);
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }
}
