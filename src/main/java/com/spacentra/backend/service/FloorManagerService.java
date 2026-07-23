package com.spacentra.backend.service;

import static java.lang.Math.log;
import static java.lang.StrictMath.log;

import com.spacentra.backend.dto.AuthResponse;
import com.spacentra.backend.dto.FloorManagerRequest;
import com.spacentra.backend.entity.Space;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.enums.Role;
import com.spacentra.backend.exception.CustomException;
import com.spacentra.backend.repository.SpaceRepository;
import com.spacentra.backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class FloorManagerService {

    private final UserRepository userRepository;
    private final SpaceRepository spaceRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthResponse createFloorManager(FloorManagerRequest request, String ownerEmail) {
        log.info("Owner {} is creating a Floor Manager account for space: {}", ownerEmail, request.getSpaceId());

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new CustomException("Email '" + request.getEmail() + "' is already registered", HttpStatus.CONFLICT);
        }

        Space space = spaceRepository.findById(request.getSpaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Space not found"));

        if (!space.getOwnerId().equals(owner.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only assign floor managers to your own spaces");
        }

        String employeeId = "FM-" + java.time.Year.now().getValue() + String.format("%03d", new java.util.Random().nextInt(1000));

        User manager = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.FLOOR_MANAGER)
                .managerRole(request.getRole())
                .gender(request.getGender())
                .assignedFloor(request.getAssignedFloor())
                .shiftTiming(request.getShiftTiming())
                .joiningDate(request.getJoiningDate())
                .employeeId(employeeId)
                .status(request.getStatus() != null && request.getStatus().equalsIgnoreCase("INACTIVE") ? com.spacentra.backend.enums.UserStatus.SUSPENDED : com.spacentra.backend.enums.UserStatus.ACTIVE)
                .phone(request.getPhone())
                .spaceId(space.getId())
                .createdByOwnerId(owner.getId())
                .createdAt(LocalDateTime.now())
                .build();

        manager = userRepository.save(manager);
        
        if (space.getFloorManagerIds() == null) {
            space.setFloorManagerIds(new java.util.ArrayList<>());
        }
        space.getFloorManagerIds().add(manager.getId());
        spaceRepository.save(space);

        log.info("Floor Manager account created: {} for space: {}", manager.getEmail(), space.getId());

        return AuthResponse.builder()
                .id(manager.getId())
                .role(Role.FLOOR_MANAGER)
                .name(manager.getName())
                .email(manager.getEmail())
                .employeeId(manager.getEmployeeId())
                .message("Floor Manager account created successfully by Owner. They can now login at POST /auth/login")
                .build();
    }

    public java.util.List<com.spacentra.backend.dto.UserResponse> getAllFloorManagers(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        return userRepository.findByCreatedByOwnerIdAndRole(owner.getId(), Role.FLOOR_MANAGER).stream()
                .map(this::mapToUserResponse)
                .collect(java.util.stream.Collectors.toList());
    }

    public com.spacentra.backend.dto.UserResponse updateFloorManager(String fmId, FloorManagerRequest request, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        User manager = userRepository.findById(fmId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Floor Manager not found"));

        if (!owner.getId().equals(manager.getCreatedByOwnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only update your own floor managers");
        }

        manager.setName(request.getName());
        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            manager.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        manager.setPhone(request.getPhone());
        manager.setManagerRole(request.getRole());
        manager.setGender(request.getGender());
        manager.setAssignedFloor(request.getAssignedFloor());
        manager.setShiftTiming(request.getShiftTiming());
        manager.setJoiningDate(request.getJoiningDate());
        if (request.getStatus() != null) {
            manager.setStatus(request.getStatus().equalsIgnoreCase("INACTIVE") ? com.spacentra.backend.enums.UserStatus.SUSPENDED : com.spacentra.backend.enums.UserStatus.ACTIVE);
        }
        
        // Handle space update if changed
        if (!manager.getSpaceId().equals(request.getSpaceId())) {
            // Remove from old space
            Space oldSpace = spaceRepository.findById(manager.getSpaceId()).orElse(null);
            if (oldSpace != null && oldSpace.getFloorManagerIds() != null) {
                oldSpace.getFloorManagerIds().remove(manager.getId());
                spaceRepository.save(oldSpace);
            }
            
            // Add to new space
            Space newSpace = spaceRepository.findById(request.getSpaceId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "New space not found"));
            if (!newSpace.getOwnerId().equals(owner.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only assign floor managers to your own spaces");
            }
            if (newSpace.getFloorManagerIds() == null) {
                newSpace.setFloorManagerIds(new java.util.ArrayList<>());
            }
            newSpace.getFloorManagerIds().add(manager.getId());
            spaceRepository.save(newSpace);
            
            manager.setSpaceId(request.getSpaceId());
        }
        
        manager = userRepository.save(manager);
        return mapToUserResponse(manager);
    }

    public void deleteFloorManager(String fmId, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Owner not found"));

        User manager = userRepository.findById(fmId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Floor Manager not found"));

        if (!owner.getId().equals(manager.getCreatedByOwnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own floor managers");
        }

        Space space = spaceRepository.findById(manager.getSpaceId()).orElse(null);
        if (space != null && space.getFloorManagerIds() != null) {
            space.getFloorManagerIds().remove(manager.getId());
            spaceRepository.save(space);
        }

        userRepository.delete(manager);
    }

    private com.spacentra.backend.dto.UserResponse mapToUserResponse(User user) {
        return com.spacentra.backend.dto.UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getManagerRole() != null ? user.getManagerRole() : user.getRole().name())
                .gender(user.getGender())
                .assignedFloor(user.getAssignedFloor())
                .shiftTiming(user.getShiftTiming())
                .joiningDate(user.getJoiningDate())
                .employeeId(user.getEmployeeId())
                .phone(user.getPhone())
                .status(user.getStatus())
                .spaceId(user.getSpaceId())
                .build();
    }
}
