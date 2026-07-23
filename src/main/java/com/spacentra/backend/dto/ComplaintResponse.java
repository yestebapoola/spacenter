package com.spacentra.backend.dto;

import com.spacentra.backend.entity.ActivityLog;
import com.spacentra.backend.entity.ComplaintCategory;
import com.spacentra.backend.entity.ComplaintStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
public class ComplaintResponse {
    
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
    
    private List<ActivityLog> activityLog;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
