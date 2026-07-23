package com.spacentra.backend.dto;

import lombok.Data;

@Data
public class InquiryUpdateRequest {
    private String status; // COUNTERED, ACCEPTED, REJECTED
    private String message;
}
