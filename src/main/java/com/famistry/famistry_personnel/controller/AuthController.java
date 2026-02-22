package com.famistry.famistry_personnel.controller;

import com.famistry.famistry_personnel.model.User;
import com.famistry.famistry_personnel.repository.UserRepository;
import com.famistry.famistry_personnel.service.GoogleAuthService;
import com.famistry.famistry_personnel.service.GoogleTokenVerifier;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "APIs for user authentication with Google OAuth")
public class AuthController {

    private final GoogleAuthService googleAuthService;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final UserRepository userRepository;

    public AuthController(GoogleAuthService googleAuthService, 
                         GoogleTokenVerifier googleTokenVerifier,
                         UserRepository userRepository) {
        this.googleAuthService = googleAuthService;
        this.googleTokenVerifier = googleTokenVerifier;
        this.userRepository = userRepository;
    }

    @PostMapping("/google")
    @Operation(summary = "Google OAuth Authentication", description = "Authenticates a user via Google OAuth ID token and returns a JWT token for subsequent API calls")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Authentication successful, JWT token returned"),
        @ApiResponse(responseCode = "400", description = "Invalid or missing ID token"),
        @ApiResponse(responseCode = "401", description = "Token verification failed")
    })
    public Mono<ResponseEntity<?>> authenticateWithGoogle(@RequestBody Map<String, String> request) {
        String idToken = request.get("idToken");
        
        if (idToken == null || idToken.trim().isEmpty()) {
            return Mono.just(ResponseEntity.badRequest().body(Map.of("error", "ID token is required")));
        }

        return googleTokenVerifier.verifyToken(idToken)
                .<ResponseEntity<?>>flatMap(payload -> {
                    // Find or create user
                    return Mono.fromCallable(() -> userRepository.findByGoogleId(payload.getSubject()))
                            .flatMap(optionalUser -> {
                                if (optionalUser.isPresent()) {
                                    return Mono.just(optionalUser.get());
                                } else {
                                    return Mono.fromCallable(() -> {
                                        User newUser = new User(
                                            payload.getSubject(),
                                            payload.getEmail(),
                                            payload.getName(),
                                            payload.getPicture(),
                                            payload.isEmailVerified()
                                        );
                                        return userRepository.save(newUser);
                                    });
                                }
                            })
                            .flatMap(user -> {
                                // Update user info if needed
                                boolean needsUpdate = false;
                                if (!user.getName().equals(payload.getName())) {
                                    user.setName(payload.getName());
                                    needsUpdate = true;
                                }
                                if (!user.getPicture().equals(payload.getPicture())) {
                                    user.setPicture(payload.getPicture());
                                    needsUpdate = true;
                                }
                                if (needsUpdate) {
                                    user.updateTimestamp();
                                    return Mono.fromCallable(() -> userRepository.save(user));
                                }
                                return Mono.just(user);
                            })
                            .map(user -> {
                                // Generate JWT token
                                GoogleAuthService.GoogleUser googleUser = new GoogleAuthService.GoogleUser();
                                googleUser.setId(user.getGoogleId());
                                googleUser.setEmail(user.getEmail());
                                googleUser.setName(user.getName());
                                googleUser.setPicture(user.getPicture());
                                
                                String jwtToken = googleAuthService.generateJwtToken(googleUser);
                                
                                return ResponseEntity.ok(Map.of(
                                    "token", jwtToken,
                                    "user", Map.of(
                                        "id", user.getId(),
                                        "googleId", user.getGoogleId(),
                                        "email", user.getEmail(),
                                        "name", user.getName(),
                                        "picture", user.getPicture()
                                    )
                                ));
                            });
                })
                .onErrorResume(throwable -> {
                    return Mono.just(ResponseEntity.badRequest().body(Map.of("error", "Authentication failed: " + throwable.getMessage())));
                });
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validateToken(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid authorization header"));
        }

        String token = authHeader.substring(7);
        var claimsOptional = googleAuthService.validateJwtToken(token);
        
        if (claimsOptional.isPresent()) {
            var claims = claimsOptional.get();
            return ResponseEntity.ok(Map.of(
                "valid", true,
                "user", Map.of(
                    "id", claims.getSubject(),
                    "email", claims.get("email"),
                    "name", claims.get("name")
                )
            ));
        } else {
            return ResponseEntity.ok(Map.of("valid", false));
        }
    }
}
