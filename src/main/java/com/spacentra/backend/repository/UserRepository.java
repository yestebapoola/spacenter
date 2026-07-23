package com.spacentra.backend.repository;

import com.spacentra.backend.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * UserRepository — Data Access Layer for the User collection.
 *
 * Extends MongoRepository<User, String>:
 *   - User   → the entity type this repository manages
 *   - String → the type of the @Id field (MongoDB ObjectId stored as String)
 *
 * MongoRepository automatically provides:
 *   save(user)          → insert or update a document
 *   findById(id)        → find by _id
 *   findAll()           → retrieve all documents
 *   delete(user)        → remove a document
 *   count()             → total document count
 *   ...and many more CRUD operations
 *
 * Custom Query Methods (Spring Data derives queries from method names):
 *   findByEmail    → translates to: db.users.findOne({ email: <value> })
 *   existsByEmail  → translates to: db.users.countDocuments({ email: <value> }) > 0
 *
 * No implementation class is needed — Spring Data MongoDB generates
 * a proxy implementation at runtime via reflection.
 */
@Repository
public interface UserRepository extends MongoRepository<User, String> {

    /**
     * Find a user by their email address.
     * Returns Optional.empty() if no user is found (prevents NullPointerException).
     * Used in: AuthService.login(), CustomUserDetailsService.loadUserByUsername()
     */
    Optional<User> findByEmail(String email);

    /**
     * Check if a user with the given email already exists.
     * Returns true/false without loading the full document.
     * Used in: AuthService.signup() to prevent duplicate registrations.
     */
    boolean existsByEmail(String email);

    /**
     * Find users created by a specific owner and with a specific role
     */
    java.util.List<User> findByCreatedByOwnerIdAndRole(String createdByOwnerId, com.spacentra.backend.enums.Role role);
    
    /**
     * Find a user by their employeeId.
     */
    Optional<User> findByEmployeeId(String employeeId);
}
