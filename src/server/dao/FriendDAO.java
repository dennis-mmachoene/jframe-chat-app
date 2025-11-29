package server.dao;

import common.model.FriendRequest;
import common.model.FriendRequest.RequestStatus;
import server.config.DatabaseConfig;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for Friend and FriendRequest operations
 */
public class FriendDAO {
    private final DatabaseConfig dbConfig;
    
    public FriendDAO() {
        this.dbConfig = DatabaseConfig.getInstance();
    }
    
    /**
     * Send a friend request
     */
    public FriendRequest sendFriendRequest(int senderId, int receiverId) throws SQLException {
        // Check if friendship already exists
        if (areFriends(senderId, receiverId)) {
            throw new SQLException("Users are already friends");
        }
        
        // Check if request already exists
        FriendRequest existing = getExistingRequest(senderId, receiverId);
        if (existing != null) {
            if (existing.getStatus() == RequestStatus.PENDING) {
                throw new SQLException("Friend request already sent");
            }
        }
        
        String sql = "INSERT INTO friend_requests (sender_id, receiver_id, status) " +
                    "VALUES (?, ?, 'pending') " +
                    "ON CONFLICT (sender_id, receiver_id) " +
                    "DO UPDATE SET status = 'pending', updated_at = CURRENT_TIMESTAMP " +
                    "RETURNING request_id, created_at, updated_at";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, senderId);
            stmt.setInt(2, receiverId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    FriendRequest request = new FriendRequest();
                    request.setRequestId(rs.getInt("request_id"));
                    request.setSenderId(senderId);
                    request.setReceiverId(receiverId);
                    request.setStatus(RequestStatus.PENDING);
                    request.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    request.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                    return request;
                }
            }
        }
        return null;
    }
    
    /**
     * Accept a friend request
     */
    public boolean acceptFriendRequest(int requestId, int receiverId) throws SQLException {
        String sql = "UPDATE friend_requests SET status = 'accepted', updated_at = CURRENT_TIMESTAMP " +
                    "WHERE request_id = ? AND receiver_id = ? AND status = 'pending'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, requestId);
            stmt.setInt(2, receiverId);
            
            int updated = stmt.executeUpdate();
            
            // The trigger will automatically create the friendship
            return updated > 0;
        }
    }
    
    /**
     * Reject a friend request
     */
    public boolean rejectFriendRequest(int requestId, int receiverId) throws SQLException {
        String sql = "UPDATE friend_requests SET status = 'rejected', updated_at = CURRENT_TIMESTAMP " +
                    "WHERE request_id = ? AND receiver_id = ? AND status = 'pending'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, requestId);
            stmt.setInt(2, receiverId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Cancel a friend request (by sender)
     */
    public boolean cancelFriendRequest(int requestId, int senderId) throws SQLException {
        String sql = "UPDATE friend_requests SET status = 'cancelled', updated_at = CURRENT_TIMESTAMP " +
                    "WHERE request_id = ? AND sender_id = ? AND status = 'pending'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, requestId);
            stmt.setInt(2, senderId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Get pending friend requests for a user (received)
     */
    public List<FriendRequest> getPendingRequests(int userId) throws SQLException {
        String sql = "SELECT fr.*, u.username as sender_username, u.email as sender_email " +
                    "FROM friend_requests fr " +
                    "JOIN users u ON fr.sender_id = u.user_id " +
                    "WHERE fr.receiver_id = ? AND fr.status = 'pending' " +
                    "ORDER BY fr.created_at DESC";
        
        List<FriendRequest> requests = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    FriendRequest request = mapResultSetToRequest(rs);
                    requests.add(request);
                }
            }
        }
        return requests;
    }
    
    /**
     * Get sent friend requests by user
     */
    public List<FriendRequest> getSentRequests(int userId) throws SQLException {
        String sql = "SELECT fr.*, u.username as receiver_username " +
                    "FROM friend_requests fr " +
                    "JOIN users u ON fr.receiver_id = u.user_id " +
                    "WHERE fr.sender_id = ? AND fr.status = 'pending' " +
                    "ORDER BY fr.created_at DESC";
        
        List<FriendRequest> requests = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    FriendRequest request = new FriendRequest();
                    request.setRequestId(rs.getInt("request_id"));
                    request.setSenderId(rs.getInt("sender_id"));
                    request.setReceiverId(rs.getInt("receiver_id"));
                    request.setStatus(RequestStatus.valueOf(rs.getString("status").toUpperCase()));
                    request.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    request.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                    request.setReceiverUsername(rs.getString("receiver_username"));
                    requests.add(request);
                }
            }
        }
        return requests;
    }
    
    /**
     * Check if two users are friends
     */
    public boolean areFriends(int user1Id, int user2Id) throws SQLException {
        String sql = "SELECT EXISTS(SELECT 1 FROM friendships " +
                    "WHERE (user_id1 = ? AND user_id2 = ?) OR (user_id1 = ? AND user_id2 = ?))";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            int minId = Math.min(user1Id, user2Id);
            int maxId = Math.max(user1Id, user2Id);
            
            stmt.setInt(1, minId);
            stmt.setInt(2, maxId);
            stmt.setInt(3, minId);
            stmt.setInt(4, maxId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getBoolean(1);
                }
            }
        }
        return false;
    }
    
    /**
     * Remove friendship
     */
    public boolean removeFriend(int user1Id, int user2Id) throws SQLException {
        String sql = "DELETE FROM friendships " +
                    "WHERE (user_id1 = ? AND user_id2 = ?) OR (user_id1 = ? AND user_id2 = ?)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            int minId = Math.min(user1Id, user2Id);
            int maxId = Math.max(user1Id, user2Id);
            
            stmt.setInt(1, minId);
            stmt.setInt(2, maxId);
            stmt.setInt(3, minId);
            stmt.setInt(4, maxId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Get all friend IDs for a user
     */
    public List<Integer> getFriendIds(int userId) throws SQLException {
        String sql = "SELECT CASE WHEN user_id1 = ? THEN user_id2 ELSE user_id1 END as friend_id " +
                    "FROM friendships WHERE user_id1 = ? OR user_id2 = ?";
        
        List<Integer> friendIds = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setInt(2, userId);
            stmt.setInt(3, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    friendIds.add(rs.getInt("friend_id"));
                }
            }
        }
        return friendIds;
    }
    
    /**
     * Get friend count
     */
    public int getFriendCount(int userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM friendships WHERE user_id1 = ? OR user_id2 = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setInt(2, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }
    
    /**
     * Get existing request between two users
     */
    private FriendRequest getExistingRequest(int user1Id, int user2Id) throws SQLException {
        String sql = "SELECT * FROM friend_requests " +
                    "WHERE (sender_id = ? AND receiver_id = ?) OR (sender_id = ? AND receiver_id = ?)";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, user1Id);
            stmt.setInt(2, user2Id);
            stmt.setInt(3, user2Id);
            stmt.setInt(4, user1Id);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToRequest(rs);
                }
            }
        }
        return null;
    }
    
    /**
     * Map ResultSet to FriendRequest object
     */
    private FriendRequest mapResultSetToRequest(ResultSet rs) throws SQLException {
        FriendRequest request = new FriendRequest();
        request.setRequestId(rs.getInt("request_id"));
        request.setSenderId(rs.getInt("sender_id"));
        request.setReceiverId(rs.getInt("receiver_id"));
        request.setStatus(RequestStatus.valueOf(rs.getString("status").toUpperCase()));
        request.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        request.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        
        // Optional fields
        try {
            request.setSenderUsername(rs.getString("sender_username"));
            request.setSenderEmail(rs.getString("sender_email"));
        } catch (SQLException e) {
            // Columns not in query, ignore
        }
        
        return request;
    }
}