package com.valignit.auth.controller;

import com.valignit.auth.dto.AuthDtos.*;
import com.valignit.auth.model.User;
import com.valignit.auth.service.JwtService;
import com.valignit.auth.service.UserStore;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserStore userStore;
    private final JwtService jwtService;

    public AuthController(UserStore userStore, JwtService jwtService) {
        this.userStore = userStore;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        if (userStore.exists(req.username())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ErrorResponse("username already taken"));
        }
        userStore.save(req.username(), req.password(), Set.of("USER"));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        Optional<User> userOpt = userStore.findByUsername(req.username());
        // Generic message to avoid disclosing whether the username exists.
        if (userOpt.isEmpty() || !userStore.verifyPassword(userOpt.get(), req.password())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("invalid credentials"));
        }
        User user = userOpt.get();
        String token = jwtService.generateToken(user.getUsername(), user.getRoles());
        return ResponseEntity.ok(new TokenResponse(
                token, "Bearer", jwtService.getExpirationMs(), user.getUsername()));
    }

    /**
     * Internal endpoint used by the product service to verify a JWT.
     * In production this call is restricted by a NetworkPolicy so only
     * pods in the product-service namespace/label can reach it.
     */
    @PostMapping("/validate")
    public ResponseEntity<ValidateResponse> validate(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(new ValidateResponse(false, null, new String[0]));
        }
        String token = authHeader.substring(7);
        try {
            Claims claims = jwtService.parseAndValidate(token);
            @SuppressWarnings("unchecked")
            var rolesList = (java.util.List<String>) claims.get("roles");
            String[] roles = rolesList == null ? new String[0] : rolesList.toArray(new String[0]);
            return ResponseEntity.ok(new ValidateResponse(true, claims.getSubject(), roles));
        } catch (JwtException e) {
            return ResponseEntity.ok(new ValidateResponse(false, null, new String[0]));
        }
    }
}
