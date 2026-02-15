package com.famistry.famistry_personnel.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Service
public class GoogleTokenVerifier {
    
    private final WebClient webClient;
    private final String clientId;
    
    public GoogleTokenVerifier(WebClient.Builder webClientBuilder, @Value("${google.client.id}") String clientId) {
        this.webClient = webClientBuilder.build();
        this.clientId = clientId;
    }
    
    public Mono<GoogleTokenPayload> verifyToken(String idTokenString) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .scheme("https")
                        .host("oauth2.googleapis.com")
                        .path("/tokeninfo")
                        .queryParam("id_token", idTokenString)
                        .build())
                .retrieve()
                .bodyToMono(Map.class)
                .flatMap(tokenInfo -> {
                    // Verify audience
                    if (!clientId.equals(tokenInfo.get("aud"))) {
                        return Mono.error(new IllegalArgumentException("Invalid audience"));
                    }
                    
                    // Verify issuer
                    String issuer = (String) tokenInfo.get("iss");
                    if (!"accounts.google.com".equals(issuer) && !"https://accounts.google.com".equals(issuer)) {
                        return Mono.error(new IllegalArgumentException("Invalid issuer: " + issuer));
                    }
                    
                    // Verify email is verified
                    Object emailVerifiedObj = tokenInfo.get("email_verified");
                    boolean emailVerified = false;
                    
                    if (emailVerifiedObj instanceof Boolean) {
                        emailVerified = (Boolean) emailVerifiedObj;
                    } else if (emailVerifiedObj instanceof String) {
                        emailVerified = "true".equalsIgnoreCase((String) emailVerifiedObj);
                    }
                    
                    if (!emailVerified) {
                        return Mono.error(new IllegalArgumentException("Email not verified"));
                    }
                    
                    GoogleTokenPayload payload = new GoogleTokenPayload();
                    payload.setSubject((String) tokenInfo.get("sub"));
                    payload.setEmail((String) tokenInfo.get("email"));
                    payload.setName((String) tokenInfo.get("name"));
                    payload.setPicture((String) tokenInfo.get("picture"));
                    payload.setEmailVerified(emailVerified);
                    
                    return Mono.just(payload);
                });
    }
    
    public static class GoogleTokenPayload {
        private String subject;
        private String email;
        private String name;
        private String picture;
        private boolean emailVerified;
        
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getPicture() { return picture; }
        public void setPicture(String picture) { this.picture = picture; }
        
        public boolean isEmailVerified() { return emailVerified; }
        public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    }
}
