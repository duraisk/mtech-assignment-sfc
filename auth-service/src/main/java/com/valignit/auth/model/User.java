package com.valignit.auth.model;

import java.util.Set;

/**
 * In-memory user representation. In a real system this would be backed by a
 * database with password history, lockout counters, etc.
 */
public class User {
    private final String username;
    private final String passwordHash;   // BCrypt hash
    private final Set<String> roles;

    public User(String username, String passwordHash, Set<String> roles) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.roles = roles;
    }

    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Set<String> getRoles() { return roles; }
}
