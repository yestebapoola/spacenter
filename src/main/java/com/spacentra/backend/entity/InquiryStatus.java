package com.spacentra.backend.entity;

public enum InquiryStatus {
    SUBMITTED,
    AI_NEGOTIATING,
    AI_ACCEPTED,
    PENDING_OWNER_REVIEW,
    OWNER_ACCEPTED,
    OWNER_REJECTED,
    // Kept for backward compatibility if needed, or migration
    COUNTERED,
    ACCEPTED,
    REJECTED
}
