package com.spacentra.backend.dto;

import com.spacentra.backend.enums.Role;
import com.spacentra.backend.enums.UserStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponse {
    private String id;
    private String name;
    private String email;
    private String role;
    private String phone;
    private UserStatus status;
    private String spaceId;
    
    private String gender;
    private String assignedFloor;
    private String shiftTiming;
    private String joiningDate;
    private String employeeId;
}
