package com.spacentra.backend.controller;

import com.spacentra.backend.dto.AuthResponse;
import com.spacentra.backend.dto.FloorManagerRequest;
import com.spacentra.backend.service.FloorManagerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/floor-managers")
@RequiredArgsConstructor
public class FloorManagerController {

    private final FloorManagerService floorManagerService;

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<AuthResponse> createFloorManager(
            @Valid @RequestBody FloorManagerRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        return ResponseEntity.ok(floorManagerService.createFloorManager(request, userDetails.getUsername()));
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<java.util.List<com.spacentra.backend.dto.UserResponse>> getAllFloorManagers(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(floorManagerService.getAllFloorManagers(userDetails.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<com.spacentra.backend.dto.UserResponse> updateFloorManager(
            @PathVariable String id,
            @Valid @RequestBody FloorManagerRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(floorManagerService.updateFloorManager(id, request, userDetails.getUsername()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<Void> deleteFloorManager(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        floorManagerService.deleteFloorManager(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
