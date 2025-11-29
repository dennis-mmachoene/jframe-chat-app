package server.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT token generation and validation utility
 */
public class JWTUtil {
    private static final String SECRET_KEY = System.getenv().getOrDefault(
        "JWT_SECRET", 
        "your-secret-key-change-this-in-production-must-be-at-least-256-bits-long-for-hs256"
    );
    
    // Token expiration times in milliseconds
    private static final long ACCESS_TOKEN_VALIDITY = 15 * 60 * 1000; // 15 minutes
    private static final long REFRESH_TOKEN_VALIDITY = 7 * 24 * 60 * 60 * 1000; // 7 days
    
    private static final SecretKey key = Keys.hmacShaKeyFor(SECRET_KEY.getBytes(StandardCharsets.UTF_8));
    
    /**
     * Generate access token for user
     */
    public static String generateAccessToken(int userId, String email, String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("email", email);
        claims.put("username", username);
        claims.put("type", "access");
        
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(String.valueOf(userId))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ACCESS_TOKEN_VALIDITY))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
    
    /**
     * Generate refresh token for user
     */
    public static String generateRefreshToken(int userId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("type", "refresh");
        
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(String.valueOf(userId))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + REFRESH_TOKEN_VALIDITY))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
    
    /**
     * Validate token and return claims
     */
    public static Claims validateToken(String token) throws JwtException {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            throw new JwtException("Token has expired");
        } catch (UnsupportedJwtException e) {
            throw new JwtException("Token is unsupported");
        } catch (MalformedJwtException e) {
            throw new JwtException("Token is malformed");
        } catch (SignatureException e) {
            throw new JwtException("Token signature is invalid");
        } catch (IllegalArgumentException e) {
            throw new JwtException("Token is empty or null");
        }
    }
    
    /**
     * Extract user ID from token
     */
    public static Integer getUserIdFromToken(String token) {
        try {
            Claims claims = validateToken(token);
            Object userIdObj = claims.get("userId");
            if (userIdObj instanceof Integer) {
                return (Integer) userIdObj;
            } else if (userIdObj instanceof String) {
                return Integer.parseInt((String) userIdObj);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Extract username from token
     */
    public static String getUsernameFromToken(String token) {
        try {
            Claims claims = validateToken(token);
            return (String) claims.get("username");
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Extract email from token
     */
    public static String getEmailFromToken(String token) {
        try {
            Claims claims = validateToken(token);
            return (String) claims.get("email");
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Check if token is expired
     */
    public static boolean isTokenExpired(String token) {
        try {
            Claims claims = validateToken(token);
            return claims.getExpiration().before(new Date());
        } catch (JwtException e) {
            return true;
        }
    }
    
    /**
     * Check if token is access token
     */
    public static boolean isAccessToken(String token) {
        try {
            Claims claims = validateToken(token);
            return "access".equals(claims.get("type"));
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * Check if token is refresh token
     */
    public static boolean isRefreshToken(String token) {
        try {
            Claims claims = validateToken(token);
            return "refresh".equals(claims.get("type"));
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * Get token expiration time in seconds
     */
    public static long getAccessTokenValidity() {
        return ACCESS_TOKEN_VALIDITY / 1000;
    }
    
    public static long getRefreshTokenValidity() {
        return REFRESH_TOKEN_VALIDITY / 1000;
    }
}