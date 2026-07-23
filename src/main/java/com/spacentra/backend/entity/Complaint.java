package com.spacentra.backend.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@Document(collection = "complaints")
public class Complaint {
    
    @Id
    private String id;
    
    private String spaceId;
    private String bookingId;
    private String raisedByStartupId;
    
    private ComplaintCategory category;
    private String description;
    
    private ComplaintStatus status;
    private String assignedFloorManagerId;
    private String assignedFloorManagerName;
    
    private String resolutionFeedback;
    private Integer resolutionRating;
    
    private List<ActivityLog> activityLog = new ArrayList<>();
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
