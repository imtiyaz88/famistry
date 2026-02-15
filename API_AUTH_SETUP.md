# API Authentication Setup Guide

This guide explains the authentication changes made to the Famistry API to support Google OAuth integration.

## Overview

The API now includes:
- **Google OAuth Token Validation** - Validates Google access tokens
- **JWT Token Generation** - Creates JWT tokens for authenticated users
- **Spring Security Integration** - Protects all API endpoints
- **CORS Configuration** - Allows frontend to access the API

## New Components

### 1. Dependencies Added

```gradle
implementation 'org.springframework.boot:spring-boot-starter-security'
implementation 'io.jsonwebtoken:jjwt-api:0.12.3'
implementation 'io.jsonwebtoken:jjwt-impl:0.12.3'
implementation 'io.jsonwebtoken:jjwt-jackson:0.12.3'
implementation 'org.springframework.boot:spring-boot-starter-webflux'
```

### 2. Authentication Service (`GoogleAuthService`)

**Purpose**: Validates Google OAuth tokens and generates JWT tokens

**Key Methods**:
- `validateGoogleToken(String accessToken)` - Validates Google token with Google's API
- `generateJwtToken(GoogleUser user)` - Creates JWT token for authenticated user
- `validateJwtToken(String token)` - Validates JWT tokens for API requests

### 3. Security Configuration (`SecurityConfig`)

**Purpose**: Configures Spring Security to protect endpoints

**Features**:
- JWT authentication filter
- CORS configuration for frontend
- Stateless session management
- Public endpoints for authentication

### 4. Authentication Filter (`JwtAuthenticationFilter`)

**Purpose**: Extracts and validates JWT tokens from API requests

**Process**:
1. Extracts Bearer token from Authorization header
2. Validates JWT token
3. Sets authentication context if valid

### 5. Authentication Controller (`AuthController`)

**Purpose**: Handles authentication endpoints

**Endpoints**:
- `POST /api/auth/google` - Exchange Google token for JWT
- `GET /api/auth/validate` - Validate JWT token

## API Changes

### Protected Endpoints

All existing endpoints are now protected and require authentication:
- `GET /api/person`
- `POST /api/person`
- `PUT /api/person/{id}`
- `DELETE /api/person/{id}`
- All relationship endpoints
- All graph endpoints

### Public Endpoints

Only these endpoints are publicly accessible:
- `POST /api/auth/google` - Authentication endpoint
- `GET /api/auth/validate` - Token validation
- `/actuator/**` - Health checks

### Request Headers

All API requests must include:
```
Authorization: Bearer <jwt_token>
```

## Configuration

### Application Properties

```properties
# JWT Configuration
app.jwt.secret=mySecretKey123456789012345678901234567890
app.jwt.expiration=3600000

# CORS Configuration
app.cors.allowed-origins=http://localhost:3000
```

### Environment Variables

For production, use environment variables:
```bash
APP_JWT_SECRET=your-super-secret-key-here
CORS_ALLOWED_ORIGINS=https://yourdomain.com
```

## Authentication Flow

### 1. Frontend Authentication

1. User signs in with Google OAuth
2. Frontend receives Google access token
3. Frontend sends token to `/api/auth/google`
4. API validates token with Google
5. API returns JWT token
6. Frontend stores JWT token

### 2. API Requests

1. Frontend includes JWT token in Authorization header
2. API filter validates JWT token
3. Request proceeds if token is valid
4. API returns 401 if token is invalid/expired

## Error Handling

### Authentication Errors

- **400 Bad Request**: Invalid or missing Google token
- **401 Unauthorized**: Invalid or expired JWT token
- **403 Forbidden**: Insufficient permissions

### Example Error Response

```json
{
  "error": "Invalid Google token"
}
```

## Testing

### 1. Test Authentication Endpoint

```bash
curl -X POST http://localhost:8080/api/auth/google \
  -H "Content-Type: application/json" \
  -d '{"accessToken": "your-google-access-token"}'
```

### 2. Test Protected Endpoint

```bash
curl -X GET http://localhost:8080/api/person \
  -H "Authorization: Bearer your-jwt-token"
```

## Security Considerations

### JWT Security

- Use a strong, random secret key (minimum 256 bits)
- Set appropriate token expiration (1 hour recommended)
- Store secret securely in environment variables
- Rotate secrets periodically

### CORS Security

- Only allow trusted origins
- Use HTTPS in production
- Limit allowed methods and headers

### Google OAuth Security

- Validate tokens with Google's API
- Check email verification status
- Implement rate limiting

## Migration Steps

### 1. Update Dependencies

Add the new dependencies to `build.gradle` and run:
```bash
./gradlew build
```

### 2. Configure Environment

Set up environment variables for JWT secret and CORS origins.

### 3. Update Frontend

Ensure frontend:
- Sends Google tokens to `/api/auth/google`
- Stores and uses JWT tokens for API requests
- Handles 401 authentication errors

### 4. Test Integration

1. Test Google OAuth flow end-to-end
2. Verify all API endpoints require authentication
3. Test error handling and token expiration

## Troubleshooting

### Common Issues

1. **"Invalid Google token" Error**
   - Check if access token is valid
   - Verify token hasn't expired
   - Ensure proper Google OAuth setup

2. **"Invalid JWT token" Error**
   - Check token format and structure
   - Verify JWT secret matches between services
   - Check token expiration

3. **CORS Issues**
   - Verify frontend origin is allowed
   - Check preflight request handling
   - Ensure proper headers are sent

### Debug Mode

Enable debug logging:
```properties
logging.level.com.famistry.famistry_personnel=DEBUG
logging.level.org.springframework.security=DEBUG
```

## Production Checklist

- [ ] Set strong JWT secret
- [ ] Configure production CORS origins
- [ ] Enable HTTPS
- [ ] Set up monitoring for auth failures
- [ ] Implement rate limiting
- [ ] Test token refresh flow
- [ ] Verify Google OAuth client configuration
