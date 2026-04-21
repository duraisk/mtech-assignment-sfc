package com.valignit.auth.service;

import com.valignit.auth.model.User;
import jakarta.annotation.PostConstruct;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory user store. Seeded with a default admin account so the
 * service is usable out-of-the-box for the demo. Production deployments would
 * replace this with a persistent, externally-managed identity store.
 */
@Component
public class UserStore {

    private final ConcurrentHashMap<String, User> users = new ConcurrentHashMap<>();
    private final PasswordEncoder passwordEncoder;

    public UserStore(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @PostConstruct
    void seed() {
        // Default demo admin; password: Admin@12345
        users.put("admin", new User(
                "admin",
                passwordEncoder.encode("Admin@12345"),
                Set.of("ADMIN", "USER")));
    }

    public boolean exists(String username) {
        return users.containsKey(username.toLowerCase());
    }

    public User save(String username, String rawPassword, Set<String> roles) {
        User user = new User(
                username.toLowerCase(),
                passwordEncoder.encode(rawPassword),
                roles);
        users.put(user.getUsername(), user);
        return user;
    }

    public Optional<User> findByUsername(String username) {
        if (username == null) return Optional.empty();
        return Optional.ofNullable(users.get(username.toLowerCase()));
    }

    public boolean verifyPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPasswordHash());
    }
}
