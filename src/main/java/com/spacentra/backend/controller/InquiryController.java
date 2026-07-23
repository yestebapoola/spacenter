package com.spacentra.backend.controller;

import com.spacentra.backend.dto.InquiryRequest;
import com.spacentra.backend.dto.InquiryResponse;
import com.spacentra.backend.dto.InquiryUpdateRequest;
import com.spacentra.backend.service.InquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inquiries")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @PostMapping
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<InquiryResponse> submitInquiry(
            @RequestBody InquiryRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inquiryService.submitInquiry(request, userDetails.getUsername()));
    }

    @PostMapping("/{id}/chat")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<String> chatWithAi(
            @PathVariable String id,
            @RequestBody java.util.Map<String, Object> payload,
            @AuthenticationPrincipal UserDetails userDetails) {
        String message = (String) payload.get("message");
        Object proposedPriceObj = payload.get("proposedPrice");
        Double proposedPrice = proposedPriceObj != null ? Double.valueOf(proposedPriceObj.toString()) : null;
        
        return ResponseEntity.ok(inquiryService.chatWithAi(id, message, proposedPrice, userDetails.getUsername()));
    }

    @GetMapping("/{id}/messages")
    @PreAuthorize("hasAnyRole('STARTUP', 'OWNER')")
    public ResponseEntity<java.util.List<com.spacentra.backend.entity.NegotiationMessage>> getMessages(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inquiryService.getMessages(id, userDetails.getUsername()));
    }

    @PostMapping("/{id}/escalate")
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<InquiryResponse> escalateToOwner(
            @PathVariable String id,
            @RequestBody java.util.Map<String, Object> payload,
            @AuthenticationPrincipal UserDetails userDetails) {
        Object finalPriceObj = payload.get("finalPrice");
        Double finalPrice = finalPriceObj != null ? Double.valueOf(finalPriceObj.toString()) : null;
        
        return ResponseEntity.ok(inquiryService.escalateToOwner(id, finalPrice, userDetails.getUsername()));
    }

    @PostMapping("/{id}/owner-respond")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<InquiryResponse> ownerRespond(
            @PathVariable String id,
            @RequestBody java.util.Map<String, Object> payload,
            @AuthenticationPrincipal UserDetails userDetails) {
        Boolean accept = (Boolean) payload.get("accept");
        if (accept == null) accept = false;
        
        return ResponseEntity.ok(inquiryService.ownerRespond(id, accept, userDetails.getUsername()));
    }
    
    @GetMapping("/{id}/email-respond")
    public ResponseEntity<String> ownerRespondFromEmail(
            @PathVariable String id,
            @RequestParam boolean accept) {
        try {
            inquiryService.ownerRespondFromEmail(id, accept);
            String html = "<html><head><style>body { font-family: sans-serif; text-align: center; padding-top: 50px; background-color: #f9f9f9; } h1 { color: #333; }</style></head>" +
                          "<body><h1>Action Successful</h1><p>You have successfully <strong>" + (accept ? "ACCEPTED" : "DECLINED") + "</strong> the negotiation.</p>" +
                          "<p>You can close this window.</p></body></html>";
            return ResponseEntity.ok().header("Content-Type", "text/html").body(html);
        } catch (Exception e) {
            String html = "<html><head><style>body { font-family: sans-serif; text-align: center; padding-top: 50px; color: red; } </style></head>" +
                          "<body><h1>Action Failed</h1><p>" + e.getMessage() + "</p></body></html>";
            return ResponseEntity.badRequest().header("Content-Type", "text/html").body(html);
        }
    }
    
    @GetMapping("/{id}/transcription")
    @PreAuthorize("hasAnyRole('STARTUP', 'OWNER')")
    public ResponseEntity<List<com.spacentra.backend.entity.NegotiationMessage>> getTranscription(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inquiryService.getTranscription(id, userDetails.getUsername()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STARTUP', 'OWNER')")
    public ResponseEntity<List<InquiryResponse>> getInquiries(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(inquiryService.getInquiriesForUser(userDetails.getUsername()));
    }
}
