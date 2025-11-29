package server.dao;

import common.model.User;
import server.config.DatabaseConfig;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for User operations
 */
public class UserDAO {
    private final DatabaseConfig dbConfig;
    
    public UserDAO() {
        this.dbConfig = DatabaseConfig.getInstance();
    }
    
    /**
     * Create a new user account
     */
    public User createUser(String email, String username, String passwordHash) throws SQLException {
        String sql = "INSERT INTO users (email, username, password_hash) VALUES (?, ?, ?) RETURNING user_id, created_at";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, email.toLowerCase().trim());
            stmt.setString(2, username.trim());
            stmt.setString(3, passwordHash);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    User user = new User();
                    user.setUserId(rs.getInt("user_id"));
                    user.setEmail(email);
                    user.setUsername(username);
                    user.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    user.setOnline(false);
                    return user;
                }
            }
        }
        return null;
    }
    
    /**
     * Find user by email
     */
    public User findByEmail(String email) throws SQLException {
        String sql = "SELECT * FROM users WHERE email = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, email.toLowerCase().trim());
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToUser(rs);
                }
            }
        }
        return null;
    }
    
    /**
     * Find user by ID
     */
    public User findById(int userId) throws SQLException {
        String sql = "SELECT * FROM users WHERE user_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToUser(rs);
                }
            }
        }
        return null;
    }
    
    /**
     * Get password hash for authentication
     */
    public String getPasswordHash(String email) throws SQLException {
        String sql = "SELECT password_hash FROM users WHERE email = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, email.toLowerCase().trim());
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("password_hash");
                }
            }
        }
        return null;
    }
    
    /**
     * Update user online status
     */
    public void updatePresence(int userId, boolean isOnline) throws SQLException {
        String sql = "SELECT update_user_presence(?, ?)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setBoolean(2, isOnline);
            stmt.execute();
        }
    }
    
    /**
     * Update last seen timestamp
     */
    public void updateLastSeen(int userId) throws SQLException {
        String sql = "UPDATE users SET last_seen = CURRENT_TIMESTAMP WHERE user_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.executeUpdate();
        }
    }
    
    /**
     * Update user profile
     */
    public boolean updateProfile(int userId, String username, String statusMessage, String profilePicture) throws SQLException {
        StringBuilder sql = new StringBuilder("UPDATE users SET ");
        List<Object> params = new ArrayList<>();
        boolean first = true;
        
        if (username != null) {
            sql.append("username = ?");
            params.add(username);
            first = false;
        }
        
        if (statusMessage != null) {
            if (!first) sql.append(", ");
            sql.append("status_message = ?");
            params.add(statusMessage);
            first = false;
        }
        
        if (profilePicture != null) {
            if (!first) sql.append(", ");
            sql.append("profile_picture = ?");
            params.add(profilePicture);
        }
        
        sql.append(" WHERE user_id = ?");
        params.add(userId);
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Search users by email (for friend discovery)
     */
    public List<User> searchByEmail(String emailQuery) throws SQLException {
        String sql = "SELECT * FROM users WHERE email ILIKE ? LIMIT 20";
        List<User> users = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, "%" + emailQuery + "%");
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    users.add(mapResultSetToUser(rs));
                }
            }
        }
        return users;
    }
    
    /**
     * Check if email exists
     */
    public boolean emailExists(String email) throws SQLException {
        String sql = "SELECT EXISTS(SELECT 1 FROM users WHERE email = ?)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, email.toLowerCase().trim());
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBoolean(1);
                }
            }
        }
        return false;
    }
    
    /**
     * Get all friends with their presence information
     */
    public List<User> getFriendsWithPresence(int userId) throws SQLException {
        String sql = "SELECT * FROM get_friends_with_presence(?)";
        List<User> friends = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    User user = new User();
                    user.setUserId(rs.getInt("friend_id"));
                    user.setUsername(rs.getString("username"));
                    user.setEmail(rs.getString("email"));
                    user.setProfilePicture(rs.getString("profile_picture"));
                    user.setOnline(rs.getBoolean("is_online"));
                    user.setLastSeen(rs.getTimestamp("last_seen").toLocalDateTime());
                    user.setStatusMessage(rs.getString("status_message"));
                    friends.add(user);
                }
            }
        }
        return friends;
    }
    
    /**
     * Map ResultSet to User object
     */
    private User mapResultSetToUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setUserId(rs.getInt("user_id"));
        user.setEmail(rs.getString("email"));
        user.setUsername(rs.getString("username"));
        user.setProfilePicture(rs.getString("profile_picture"));
        
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            user.setCreatedAt(createdAt.toLocalDateTime());
        }
        
        Timestamp lastSeen = rs.getTimestamp("last_seen");
        if (lastSeen != null) {
            user.setLastSeen(lastSeen.toLocalDateTime());
        }
        
        user.setOnline(rs.getBoolean("is_online"));
        user.setStatusMessage(rs.getString("status_message"));
        
        return user;
    }
}