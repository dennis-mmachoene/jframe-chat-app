package server.service;

import server.config.DatabaseConfig;
import server.security.JWTUtil;

import java.sql.*;
import java.time.LocalDateTime;

/**
 * Service for managing refresh tokens in database
 */
public class RefreshTokenService {
    private final DatabaseConfig dbConfig;
    
    public RefreshTokenService() {
        this.dbConfig = DatabaseConfig.getInstance();
    }
    
    /**
     * Store refresh token in database
     */
    public boolean storeRefreshToken(int userId, String token, String deviceInfo) throws SQLException {
        String sql = "INSERT INTO refresh_tokens (user_id, token, expires_at, device_info) " +
                    "VALUES (?, ?, ?, ?)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setString(2, token);
            
            // Calculate expiration
            LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(JWTUtil.getRefreshTokenValidity());
            stmt.setTimestamp(3, Timestamp.valueOf(expiresAt));
            stmt.setString(4, deviceInfo);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Check if token is valid and not revoked
     */
    public boolean isTokenValid(String token) throws SQLException {
        String sql = "SELECT EXISTS(SELECT 1 FROM refresh_tokens " +
                    "WHERE token = ? AND is_revoked = false AND expires_at > CURRENT_TIMESTAMP)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, token);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBoolean(1);
                }
            }
        }
        return false;
    }
    
    /**
     * Revoke a refresh token
     */
    public boolean revokeToken(String token) throws SQLException {
        String sql = "UPDATE refresh_tokens SET is_revoked = true WHERE token = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, token);
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Revoke all tokens for a user
     */
    public boolean revokeAllUserTokens(int userId) throws SQLException {
        String sql = "UPDATE refresh_tokens SET is_revoked = true WHERE user_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Clean up expired tokens
     */
    public int cleanupExpiredTokens() throws SQLException {
        String sql = "DELETE FROM refresh_tokens WHERE expires_at < CURRENT_TIMESTAMP OR is_revoked = true";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            return stmt.executeUpdate();
        }
    }
}