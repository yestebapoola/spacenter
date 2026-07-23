package com.spacentra.backend.dto;

import com.spacentra.backend.entity.InquiryStatus;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class InquiryResponse {
    private String id;
    private String spaceId;
    private String spaceName;
    private String startupId;
    private String startupName;
    private InquiryStatus status;
    private String message;
    private String counterMessage;
    private Double currentProposedPrice;
    private String durationType;
    private Integer teamSize;
    private LocalDateTime createdAt;
}
