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
@Document(collection = "negotiation_messages")
public class NegotiationMessage {
    
    @Id
    private String id;
    
    private String inquiryId;
    
    private MessageSender sender;
    
    private String content;
    
    private Double proposedPrice;
    
    @CreatedDate
    private LocalDateTime createdAt;
}
