package com.spacentra.backend.dto;

import lombok.Data;

@Data
public class InquiryRequest {
    private String spaceId;
    private String message;
    private Double proposedRent;
    private String durationType;
    private Integer teamSize;
}
