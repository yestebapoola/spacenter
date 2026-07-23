package com.spacentra.backend.entity;

import com.spacentra.backend.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * User — MongoDB Document entity.
 *
 * @Document(collection = "users")
 *   Tells Spring Data MongoDB which collection to store instances of this class.
 *   Equivalent to a SQL "table" definition.
 *
 * Lombok annotations used:
 *   @Data          → generates getters, setters, equals(), hashCode(), toString()
 *   @Builder       → enables the builder pattern: User.builder().name("x").build()
 *   @NoArgsConstructor → required by MongoDB deserialization
 *   @AllArgsConstructor→ required by @Builder internals
 *
 * MongoDB field mapping:
 *   Java field name   → MongoDB document key (default: same name)
 *   id                → _id  (Spring Data MongoDB convention for @Id)
 *   passwordHash      → stores BCrypt hash, NEVER the raw password
 */
@Document(collection = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    /**
     * _id — MongoDB primary key.
     * Spring Data auto-generates a 24-character hex ObjectId string when null.
     */
    @Id
    private String id;

    /** Full name of the user. */
    private String name;

    /**
     * Email — unique identifier across the system.
     * @Indexed(unique = true) creates a unique index in MongoDB,
     * preventing duplicate registrations at the database level.
     */
    @Indexed(unique = true)
    private String email;

    /**
     * BCrypt-hashed password.
     * Stored as a 60-character hash string (e.g., $2a$10$...).
     * The raw password is NEVER stored.
     */
    private String passwordHash;

    /**
     * The user's role in the system.
     * MongoDB stores this as the enum name string (e.g., "OWNER").
     */
    private Role role;

    /** Contact phone number (optional). */
    private String phone;

    /** For Floor Managers: The space they are assigned to manage. */
    private String spaceId;

    /** For Floor Managers: The owner who created their account. */
    private String createdByOwnerId;

    private String gender;
    private String assignedFloor;
    private String managerRole;
    private String shiftTiming;
    private String joiningDate;
    private String employeeId;

    /**
     * The status of the user account.
     */
    @Builder.Default
    private com.spacentra.backend.enums.UserStatus status = com.spacentra.backend.enums.UserStatus.ACTIVE;

    /**
     * Timestamp of account creation.
     * Set once during signup; never updated.
     */
    private LocalDateTime createdAt;
}
