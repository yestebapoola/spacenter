package com.spacentra.backend.service;

import com.spacentra.backend.dto.InquiryMapper;
import com.spacentra.backend.dto.InquiryRequest;
import com.spacentra.backend.dto.InquiryResponse;
import com.spacentra.backend.dto.InquiryUpdateRequest;
import com.spacentra.backend.entity.*;
import com.spacentra.backend.enums.Role;
import com.spacentra.backend.event.NotificationEvent;
import com.spacentra.backend.repository.InquiryRepository;
import com.spacentra.backend.repository.NegotiationMessageRepository;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InquiryService {

    private final InquiryRepository inquiryRepository;
    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final InquiryMapper inquiryMapper;
    private final ApplicationEventPublisher eventPublisher;
    
    private final NegotiationMessageRepository messageRepository;
    private final GeminiNegotiationService geminiNegotiationService;
    private final EmailService emailService;

    @Transactional
    public InquiryResponse submitInquiry(InquiryRequest request, String startupEmail) {
        User startup = userRepository.findByEmail(startupEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Startup not found"));

        Space space = spaceRepository.findById(request.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        Inquiry inquiry = inquiryMapper.toEntity(request);
        inquiry.setStartupId(startup.getId());
        inquiry.setStatus(InquiryStatus.AI_NEGOTIATING);
        inquiry.setCreatedAt(LocalDateTime.now());
        
        // Initial proposed price
        if (request.getProposedRent() != null) {
            inquiry.setCurrentProposedPrice(request.getProposedRent());
        }

        Inquiry savedInquiry = inquiryRepository.save(inquiry);

        // Notify Owner that an AI negotiation has started
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(space.getOwnerId())
                .type(NotificationType.INQUIRY_RECEIVED)
                .message(String.format("Startup %s started an AI negotiation for space %s", startup.getName(), space.getName()))
                .build());

        return mapToDtoWithNames(savedInquiry);
    }

    @Transactional
    public String chatWithAi(String inquiryId, String message, Double proposedPrice, String startupEmail) {
        User startup = userRepository.findByEmail(startupEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Startup not found"));

        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));

        if (!inquiry.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your inquiry");
        }

        if (inquiry.getStatus() != InquiryStatus.AI_NEGOTIATING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inquiry is not in AI negotiation phase");
        }

        Space space = spaceRepository.findById(inquiry.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        // Update latest proposed price
        if (proposedPrice != null) {
            inquiry.setCurrentProposedPrice(proposedPrice);
            inquiryRepository.save(inquiry);
        }

        // Save Startup message
        NegotiationMessage startupMsg = NegotiationMessage.builder()
                .inquiryId(inquiryId)
                .sender(MessageSender.STARTUP)
                .content(message)
                .proposedPrice(proposedPrice)
                .createdAt(LocalDateTime.now())
                .build();
        messageRepository.save(startupMsg);

        // Notify Owner that a message was received
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(space.getOwnerId())
                .type(NotificationType.INQUIRY_COUNTERED)
                .message(String.format("Startup %s sent a negotiation message for %s.", startup.getName(), space.getName()))
                .build());

        // Get history
        List<NegotiationMessage> history = messageRepository.findByInquiryIdOrderByCreatedAtAsc(inquiryId);

        // Call Gemini
        Double minimumPrice = space.getMinimumAcceptedPrice() != null ? space.getMinimumAcceptedPrice() : space.getRatePerMonth();
        String aiResponse = geminiNegotiationService.generateReply(space.getRatePerMonth(), minimumPrice, history);

        // Save AI message
        NegotiationMessage aiMsg = NegotiationMessage.builder()
                .inquiryId(inquiryId)
                .sender(MessageSender.AI)
                .content(aiResponse)
                .createdAt(LocalDateTime.now())
                .build();
        messageRepository.save(aiMsg);

        // Notify Startup that AI responded
        eventPublisher.publishEvent(NotificationEvent.builder()
                .userId(startup.getId())
                .type(NotificationType.INQUIRY_COUNTERED)
                .message(String.format("The Space Owner's AI assistant replied to your negotiation for %s.", space.getName()))
                .build());

        // Check if accepted
        if (aiResponse.trim().toUpperCase().startsWith("ACCEPTED")) {
            inquiry.setStatus(InquiryStatus.AI_ACCEPTED);
            inquiryRepository.save(inquiry);
            
            // Notify startup
            eventPublisher.publishEvent(NotificationEvent.builder()
                    .userId(startup.getId())
                    .message("AI has accepted your proposed rate!")
                    .type(NotificationType.INQUIRY_ACCEPTED)
                    .build());
        }

        return aiResponse;
    }

    public java.util.List<NegotiationMessage> getMessages(String inquiryId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));
        
        // Security check
        if (user.getRole() == com.spacentra.backend.enums.Role.STARTUP && !inquiry.getStartupId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your inquiry");
        }
        
        return messageRepository.findByInquiryIdOrderByCreatedAtAsc(inquiryId);
    }

    @Transactional
    public InquiryResponse escalateToOwner(String inquiryId, Double finalPrice, String startupEmail) {
        User startup = userRepository.findByEmail(startupEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Startup not found"));

        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));

        if (!inquiry.getStartupId().equals(startup.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your inquiry");
        }

        if (inquiry.getStatus() != InquiryStatus.AI_NEGOTIATING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can only escalate from AI_NEGOTIATING state");
        }
        
        Space space = spaceRepository.findById(inquiry.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));
        User owner = userRepository.findById(space.getOwnerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        inquiry.setStatus(InquiryStatus.PENDING_OWNER_REVIEW);
        if (finalPrice != null) {
            inquiry.setCurrentProposedPrice(finalPrice);
        }
        
        Inquiry savedInquiry = inquiryRepository.save(inquiry);
        
        // Build transcription
        List<NegotiationMessage> history = messageRepository.findByInquiryIdOrderByCreatedAtAsc(inquiryId);
        StringBuilder transcription = new StringBuilder();
        for (NegotiationMessage msg : history) {
            transcription.append(msg.getSender()).append(": ").append(msg.getContent());
            if (msg.getProposedPrice() != null) {
                transcription.append(" (Offered: ").append(msg.getProposedPrice()).append(")");
            }
            transcription.append("\n");
        }

        // Email Owner
        String acceptUrl = "http://localhost:8080/api/inquiries/" + inquiryId + "/email-respond?accept=true";
        String declineUrl = "http://localhost:8080/api/inquiries/" + inquiryId + "/email-respond?accept=false";

        String htmlBody = "<h2>Negotiation Escalated</h2>" +
                "<p>Startup <strong>" + startup.getName() + "</strong> has escalated their negotiation for space <strong>" + space.getName() + "</strong>.</p>" +
                "<p><strong>Final proposed price:</strong> $" + inquiry.getCurrentProposedPrice() + "</p>" +
                "<h3>--- AI Negotiation Transcription ---</h3>" +
                "<pre style=\"background-color:#f4f4f4;padding:15px;border-radius:5px;\">" + transcription.toString() + "</pre>" +
                "<br/>" +
                "<a href=\"" + acceptUrl + "\" style=\"display:inline-block;padding:10px 20px;background-color:#4CAF50;color:white;text-decoration:none;border-radius:5px;margin-right:10px;\">Accept Offer</a>" +
                "<a href=\"" + declineUrl + "\" style=\"display:inline-block;padding:10px 20px;background-color:#f44336;color:white;text-decoration:none;border-radius:5px;\">Decline Offer</a>";
                
        emailService.sendHtmlEmail(owner.getEmail(), "Negotiation Escalated for Space: " + space.getName(), htmlBody);

        return mapToDtoWithNames(savedInquiry);
    }

    @Transactional
    public InquiryResponse ownerRespond(String inquiryId, boolean accept, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));

        Space space = spaceRepository.findById(inquiry.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        if (!space.getOwnerId().equals(owner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this space");
        }

        if (inquiry.getStatus() != InquiryStatus.PENDING_OWNER_REVIEW && inquiry.getStatus() != InquiryStatus.AI_NEGOTIATING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inquiry is not pending your review");
        }

        inquiry.setStatus(accept ? InquiryStatus.OWNER_ACCEPTED : InquiryStatus.OWNER_REJECTED);
        Inquiry savedInquiry = inquiryRepository.save(inquiry);
        
        User startup = userRepository.findById(inquiry.getStartupId()).orElse(null);
        if (startup != null) {
            String decision = accept ? "ACCEPTED" : "REJECTED";
            String color = accept ? "green" : "red";
            String startupHtml = "<h2>Negotiation Update</h2>" +
                                 "<p>The owner has <strong style=\"color:" + color + ";\">" + decision + "</strong> your escalated offer of $" + inquiry.getCurrentProposedPrice() + " for space <strong>" + space.getName() + "</strong>.</p>";
            emailService.sendHtmlEmail(startup.getEmail(), "Owner " + decision + " your offer", startupHtml);
        }

        return mapToDtoWithNames(savedInquiry);
    }

    @Transactional
    public InquiryResponse ownerRespondFromEmail(String inquiryId, boolean accept) {
        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));

        Space space = spaceRepository.findById(inquiry.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        if (inquiry.getStatus() != InquiryStatus.PENDING_OWNER_REVIEW && inquiry.getStatus() != InquiryStatus.AI_NEGOTIATING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inquiry is not pending your review");
        }

        inquiry.setStatus(accept ? InquiryStatus.OWNER_ACCEPTED : InquiryStatus.OWNER_REJECTED);
        Inquiry savedInquiry = inquiryRepository.save(inquiry);
        
        User startup = userRepository.findById(inquiry.getStartupId()).orElse(null);
        if (startup != null) {
            String decision = accept ? "ACCEPTED" : "REJECTED";
            String color = accept ? "green" : "red";
            String startupHtml = "<h2>Negotiation Update</h2>" +
                                 "<p>The owner has <strong style=\"color:" + color + ";\">" + decision + "</strong> your escalated offer of $" + inquiry.getCurrentProposedPrice() + " for space <strong>" + space.getName() + "</strong>.</p>";
            emailService.sendHtmlEmail(startup.getEmail(), "Owner " + decision + " your offer", startupHtml);
        }

        return mapToDtoWithNames(savedInquiry);
    }
    
    public List<NegotiationMessage> getTranscription(String inquiryId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));
                
        Space space = spaceRepository.findById(inquiry.getSpaceId()).orElse(null);

        boolean isStartup = user.getId().equals(inquiry.getStartupId());
        boolean isOwner = space != null && space.getOwnerId().equals(user.getId());

        if (!isStartup && !isOwner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to view this negotiation");
        }

        return messageRepository.findByInquiryIdOrderByCreatedAtAsc(inquiryId);
    }

    public List<InquiryResponse> getInquiriesForUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        List<Inquiry> inquiries;
        if (user.getRole() == Role.STARTUP) {
            inquiries = inquiryRepository.findByStartupId(user.getId());
        } else if (user.getRole() == Role.OWNER) {
            List<String> spaceIds = spaceRepository.findByOwnerId(user.getId())
                    .stream().map(Space::getId).collect(Collectors.toList());
            inquiries = inquiryRepository.findBySpaceIdIn(spaceIds);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid role");
        }

        return inquiries.stream().map(this::mapToDtoWithNames).collect(Collectors.toList());
    }

    private InquiryResponse mapToDtoWithNames(Inquiry inquiry) {
        InquiryResponse response = inquiryMapper.toDto(inquiry);
        if (inquiry.getSpaceId() != null) {
            spaceRepository.findById(inquiry.getSpaceId()).ifPresent(space -> response.setSpaceName(space.getName()));
        }
        if (inquiry.getStartupId() != null) {
            userRepository.findById(inquiry.getStartupId()).ifPresent(startup -> response.setStartupName(startup.getName()));
        }
        return response;
    }
}
