package com.famistry.famistry_personnel.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

@Service
public class GoogleAuthService {

    private static final String GOOGLE_TOKEN_INFO_URL = "https://www.googleapis.com/oauth2/v2/tokeninfo";
    private final WebClient webClient;
    private final SecretKey jwtSigningKey;

    public GoogleAuthService(@Value("${app.jwt.secret:mySecretKey123456789012345678901234567890}") String jwtSecret) {
        this.webClient = WebClient.builder().build();
        this.jwtSigningKey = Keys.hmacShaKeyFor(jwtSecret.getBytes());
    }

    /**
     * Validates Google OAuth token and returns user information
     */
    public Optional<GoogleUser> validateGoogleToken(String accessToken) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> tokenInfo = webClient.get()
                    .uri(GOOGLE_TOKEN_INFO_URL + "?access_token=" + accessToken)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (tokenInfo != null && tokenInfo.containsKey("email")) {
                GoogleUser user = new GoogleUser();
                user.setId((String) tokenInfo.get("user_id"));
                user.setEmail((String) tokenInfo.get("email"));
                user.setName((String) tokenInfo.get("name"));
                user.setPicture((String) tokenInfo.get("picture"));
                user.setGivenName((String) tokenInfo.get("given_name"));
                user.setFamilyName((String) tokenInfo.get("family_name"));
                user.setEmailVerified(Boolean.valueOf((String) tokenInfo.getOrDefault("verified_email", "false")));
                
                return Optional.of(user);
            }
        } catch (Exception e) {
            // Invalid token or network error
            return Optional.empty();
        }
        return Optional.empty();
    }

    /**
     * Generates a JWT token for the authenticated user
     */
    public String generateJwtToken(GoogleUser user) {
        long expirationTime = 3600000; // 1 hour in milliseconds
        
        return Jwts.builder()
                .subject(user.getId())
                .claim("email", user.getEmail())
                .claim("name", user.getName())
                .claim("picture", user.getPicture())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(jwtSigningKey)
                .compact();
    }

    /**
     * Validates JWT token and returns claims
     */
    public Optional<Claims> validateJwtToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(jwtSigningKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            
            return Optional.of(claims);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public static class GoogleUser {
        private String id;
        private String email;
        private String name;
        private String picture;
        private String givenName;
        private String familyName;
        private Boolean emailVerified;

        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getPicture() { return picture; }
        public void setPicture(String picture) { this.picture = picture; }
        
        public String getGivenName() { return givenName; }
        public void setGivenName(String givenName) { this.givenName = givenName; }
        
        public String getFamilyName() { return familyName; }
        public void setFamilyName(String familyName) { this.familyName = familyName; }
        
        public Boolean getEmailVerified() { return emailVerified; }
        public void setEmailVerified(Boolean emailVerified) { this.emailVerified = emailVerified; }
    }
}
