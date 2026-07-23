package com.spacentra.backend.controller;

import com.spacentra.backend.dto.SpaceRequest;
import com.spacentra.backend.dto.SpaceResponse;
import com.spacentra.backend.service.SpaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/spaces")
@RequiredArgsConstructor
public class SpaceController {

    private final SpaceService spaceService;

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<SpaceResponse> createSpace(
            @Valid @RequestBody SpaceRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        SpaceResponse response = spaceService.createSpace(request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<SpaceResponse> updateSpace(
            @PathVariable String id,
            @Valid @RequestBody SpaceRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        SpaceResponse response = spaceService.updateSpace(id, request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<Void> deleteSpace(
            @PathVariable String id,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        spaceService.deleteSpace(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my-spaces")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<List<SpaceResponse>> getMySpaces(
            @AuthenticationPrincipal UserDetails userDetails) {
        
        List<SpaceResponse> spaces = spaceService.getMySpaces(userDetails.getUsername());
        return ResponseEntity.ok(spaces);
    }

    @GetMapping("/search")
    public ResponseEntity<org.springframework.data.domain.Page<SpaceResponse>> searchSpaces(
            @RequestParam(required = false) Double minBudget,
            @RequestParam(required = false) Double maxBudget,
            @RequestParam(required = false) Integer teamSize,
            @RequestParam(required = false) List<String> facilities,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(spaceService.searchSpaces(minBudget, maxBudget, teamSize, facilities, lat, lng, radiusKm, page, size));
    }

    @GetMapping
    public ResponseEntity<List<SpaceResponse>> getAllSpaces() {
        return ResponseEntity.ok(spaceService.getAllSpaces());
    }

    @GetMapping("/{id}")
    public ResponseEntity<SpaceResponse> getSpaceById(@PathVariable String id) {
        return ResponseEntity.ok(spaceService.getSpaceById(id));
    }
}
