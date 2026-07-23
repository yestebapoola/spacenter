package com.spacentra.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "inquiries")
public class Inquiry {
    
    @Id
    private String id;
    
    private String spaceId;
    
    private String startupId;
    
    private InquiryStatus status;
    
    private String message;
    
    private String counterMessage;
    
    private Double currentProposedPrice;
    
    private String durationType;
    private Integer teamSize;
    
    @CreatedDate
    private LocalDateTime createdAt;
}
