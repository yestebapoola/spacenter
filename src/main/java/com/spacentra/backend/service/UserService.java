package com.spacentra.backend.service;

import com.spacentra.backend.dto.*;
import com.spacentra.backend.entity.User;
import com.spacentra.backend.enums.Role;
import com.spacentra.backend.enums.UserStatus;
import com.spacentra.backend.exception.CustomException;
import com.spacentra.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public UserResponse updateUserRole(String id, UpdateUserRoleRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new CustomException("User not found", HttpStatus.NOT_FOUND));
        
        if (user.getRole() == Role.ADMIN && request.getRole() != Role.ADMIN) {
            throw new CustomException("Cannot demote Root Administrator", HttpStatus.FORBIDDEN);
        }

        user.setRole(request.getRole());
        userRepository.save(user);
        log.info("User {} role updated to {}", user.getEmail(), request.getRole());
        return mapToResponse(user);
    }

    public UserResponse updateUserStatus(String id, UpdateUserStatusRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new CustomException("User not found", HttpStatus.NOT_FOUND));

        if (user.getRole() == Role.ADMIN && request.getStatus() == UserStatus.SUSPENDED) {
            throw new CustomException("Cannot suspend Root Administrator", HttpStatus.FORBIDDEN);
        }

        user.setStatus(request.getStatus());
        userRepository.save(user);
        log.info("User {} status updated to {}", user.getEmail(), request.getStatus());
        return mapToResponse(user);
    }

    public UserResponse updateProfile(String email, UpdateProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new CustomException("User not found", HttpStatus.NOT_FOUND));

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            user.setPhone(request.getPhone());
        }

        userRepository.save(user);
        log.info("User {} updated their profile", user.getEmail());
        return mapToResponse(user);
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .phone(user.getPhone())
                .status(user.getStatus() != null ? user.getStatus() : UserStatus.ACTIVE)
                .spaceId(user.getSpaceId())
                .build();
    }
}
