package com.spacentra.backend.dto;

import com.spacentra.backend.entity.ComplaintStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ComplaintUpdateRequest {
    
    private ComplaintStatus status;
    private String assignedFloorManagerId;
    private String note;
    
    private String resolutionFeedback;
    private Integer resolutionRating;
}
