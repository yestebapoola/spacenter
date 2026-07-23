package com.spacentra.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLog {
    private LocalDateTime timestamp;
    private String actorId;
    private String actorRole;
    private String action;
    private String note;
}
