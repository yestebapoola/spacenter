package com.spacentra.backend.service;

import com.spacentra.backend.dto.SpaceMapper;
import com.spacentra.backend.dto.SpaceRequest;
import com.spacentra.backend.dto.SpaceResponse;
import com.spacentra.backend.entity.Space;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpaceService {

    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final SpaceMapper spaceMapper;

    public SpaceResponse createSpace(SpaceRequest request, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        Space space = spaceMapper.toEntity(request);
        space.setOwnerId(owner.getId());
        calculateAvailableSeats(space);
        
        Space savedSpace = spaceRepository.save(space);
        log.info("Space created successfully: {} by owner: {}", savedSpace.getId(), ownerEmail);
        
        return spaceMapper.toDto(savedSpace);
    }

    public SpaceResponse updateSpace(String spaceId, SpaceRequest request, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        Space space = spaceRepository.findById(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        if (!space.getOwnerId().equals(owner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this space");
        }

        spaceMapper.updateEntityFromDto(request, space);
        calculateAvailableSeats(space);
        Space updatedSpace = spaceRepository.save(space);
        
        log.info("Space updated successfully: {}", spaceId);
        return spaceMapper.toDto(updatedSpace);
    }

    public void deleteSpace(String spaceId, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        Space space = spaceRepository.findById(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        if (!space.getOwnerId().equals(owner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this space");
        }

        spaceRepository.delete(space);
        log.info("Space deleted successfully: {}", spaceId);
    }

    public List<SpaceResponse> getAllSpaces() {
        return spaceRepository.findAll().stream()
                .map(spaceMapper::toDto)
                .collect(Collectors.toList());
    }

    public SpaceResponse getSpaceById(String spaceId) {
        Space space = spaceRepository.findById(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));
        return spaceMapper.toDto(space);
    }

    public List<SpaceResponse> getMySpaces(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        return spaceRepository.findByOwnerId(owner.getId()).stream()
                .map(spaceMapper::toDto)
                .collect(Collectors.toList());
    }

    public Page<SpaceResponse> searchSpaces(Double minBudget, Double maxBudget, Integer teamSize, List<String> facilities, Double lat, Double lng, Double radiusKm, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return spaceRepository.searchSpaces(minBudget, maxBudget, teamSize, facilities, lat, lng, radiusKm, pageable)
                .map(spaceMapper::toDto);
    }

    private void calculateAvailableSeats(Space space) {
        int total = space.getTotalCapacity() != null ? space.getTotalCapacity() : 0;
        int occupied = space.getOccupiedCapacity() != null ? space.getOccupiedCapacity() : 0;
        space.setAvailableSeats(Math.max(0, total - occupied));
    }
}
