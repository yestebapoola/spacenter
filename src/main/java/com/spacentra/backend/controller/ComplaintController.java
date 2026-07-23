package com.spacentra.backend.controller;

import com.spacentra.backend.dto.ComplaintRequest;
import com.spacentra.backend.dto.ComplaintResponse;
import com.spacentra.backend.dto.ComplaintUpdateRequest;
import com.spacentra.backend.service.ComplaintService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;

    @PostMapping
    @PreAuthorize("hasRole('STARTUP')")
    public ResponseEntity<ComplaintResponse> createComplaint(
            @Valid @RequestBody ComplaintRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(complaintService.createComplaint(request, userDetails.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('STARTUP', 'OWNER', 'FLOOR_MANAGER')")
    public ResponseEntity<ComplaintResponse> updateComplaint(
            @PathVariable String id,
            @Valid @RequestBody ComplaintUpdateRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(complaintService.updateComplaint(id, request, userDetails.getUsername()));
    }

    @GetMapping
    public ResponseEntity<List<ComplaintResponse>> getComplaints(
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(complaintService.getComplaintsForUser(userDetails.getUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComplaintResponse> getComplaint(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(complaintService.getComplaintById(id, userDetails.getUsername()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('STARTUP', 'OWNER')")
    public ResponseEntity<Void> deleteComplaint(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        complaintService.deleteComplaint(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
