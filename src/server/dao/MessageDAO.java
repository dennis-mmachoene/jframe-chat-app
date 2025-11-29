package server.dao;

import common.model.Message;
import common.model.Message.DeliveryStatus;
import common.model.Message.MessageType;
import server.config.DatabaseConfig;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for Message operations
 */
public class MessageDAO {
    private final DatabaseConfig dbConfig;
    
    public MessageDAO() {
        this.dbConfig = DatabaseConfig.getInstance();
    }
    
    /**
     * Save a new message
     */
    public Message saveMessage(Message message) throws SQLException {
        String sql = "INSERT INTO messages (sender_id, receiver_id, message_type, content, media_id, reply_to_message_id) " +
                    "VALUES (?, ?, ?, ?, ?, ?) RETURNING message_id, created_at";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, message.getSenderId());
            stmt.setInt(2, message.getReceiverId());
            stmt.setString(3, message.getType().name().toLowerCase());
            stmt.setString(4, message.getContent());
            
            if (message.getMediaId() != null) {
                stmt.setInt(5, message.getMediaId());
            } else {
                stmt.setNull(5, Types.INTEGER);
            }
            
            if (message.getReplyToMessageId() != null) {
                stmt.setInt(6, message.getReplyToMessageId());
            } else {
                stmt.setNull(6, Types.INTEGER);
            }
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    message.setMessageId(rs.getInt("message_id"));
                    message.setTimestamp(rs.getTimestamp("created_at").toLocalDateTime());
                    message.setDeliveryStatus(DeliveryStatus.SENT);
                    
                    // Create initial receipt
                    createReceipt(message.getMessageId(), message.getReceiverId(), "sent");
                    
                    return message;
                }
            }
        }
        return null;
    }
    
    /**
     * Get conversation between two users
     */
    public List<Message> getConversation(int user1Id, int user2Id, int limit, int offset) throws SQLException {
        String sql = "SELECT * FROM get_conversation(?, ?, ?, ?)";
        List<Message> messages = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, user1Id);
            stmt.setInt(2, user2Id);
            stmt.setInt(3, limit);
            stmt.setInt(4, offset);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Message message = new Message();
                    message.setMessageId(rs.getInt("message_id"));
                    message.setSenderId(rs.getInt("sender_id"));
                    message.setReceiverId(rs.getInt("receiver_id"));
                    message.setType(MessageType.valueOf(rs.getString("message_type").toUpperCase()));
                    message.setContent(rs.getString("content"));
                    
                    Integer mediaId = (Integer) rs.getObject("media_id");
                    message.setMediaId(mediaId);
                    
                    message.setTimestamp(rs.getTimestamp("created_at").toLocalDateTime());
                    message.setSenderUsername(rs.getString("sender_username"));
                    
                    String status = rs.getString("delivery_status");
                    message.setDeliveryStatus(DeliveryStatus.valueOf(status.toUpperCase()));
                    
                    messages.add(message);
                }
            }
        }
        
        // Reverse to get chronological order (most recent at bottom)
        List<Message> reversed = new ArrayList<>();
        for (int i = messages.size() - 1; i >= 0; i--) {
            reversed.add(messages.get(i));
        }
        
        return reversed;
    }
    
    /**
     * Get message by ID
     */
    public Message getMessageById(int messageId) throws SQLException {
        String sql = "SELECT m.*, u.username as sender_username FROM messages m " +
                    "JOIN users u ON m.sender_id = u.user_id WHERE m.message_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, messageId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToMessage(rs);
                }
            }
        }
        return null;
    }
    
    /**
     * Update message content (edit)
     */
    public boolean updateMessage(int messageId, String newContent) throws SQLException {
        String sql = "UPDATE messages SET content = ?, edited_at = CURRENT_TIMESTAMP WHERE message_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, newContent);
            stmt.setInt(2, messageId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Mark message as deleted
     */
    public boolean deleteMessage(int messageId) throws SQLException {
        String sql = "UPDATE messages SET is_deleted = true WHERE message_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, messageId);
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Create message receipt (delivery/read status)
     */
    public void createReceipt(int messageId, int userId, String status) throws SQLException {
        String sql = "INSERT INTO message_receipts (message_id, user_id, status) " +
                    "VALUES (?, ?, ?) ON CONFLICT (message_id, user_id, status) DO NOTHING";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, messageId);
            stmt.setInt(2, userId);
            stmt.setString(3, status);
            stmt.executeUpdate();
        }
    }
    
    /**
     * Mark message as delivered
     */
    public void markAsDelivered(int messageId, int userId) throws SQLException {
        createReceipt(messageId, userId, "delivered");
    }
    
    /**
     * Mark message as read
     */
    public void markAsRead(int messageId, int userId) throws SQLException {
        createReceipt(messageId, userId, "read");
    }
    
    /**
     * Mark all messages in conversation as read
     */
    public void markConversationAsRead(int userId, int otherUserId) throws SQLException {
        String sql = "INSERT INTO message_receipts (message_id, user_id, status) " +
                    "SELECT m.message_id, ?, 'read' FROM messages m " +
                    "WHERE m.sender_id = ? AND m.receiver_id = ? " +
                    "AND NOT EXISTS (SELECT 1 FROM message_receipts mr " +
                    "WHERE mr.message_id = m.message_id AND mr.user_id = ? AND mr.status = 'read') " +
                    "ON CONFLICT (message_id, user_id, status) DO NOTHING";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setInt(2, otherUserId);
            stmt.setInt(3, userId);
            stmt.setInt(4, userId);
            stmt.executeUpdate();
        }
    }
    
    /**
     * Get unread message count for user
     */
    public int getUnreadCount(int userId, int fromUserId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages m " +
                    "LEFT JOIN message_receipts mr ON m.message_id = mr.message_id " +
                    "AND mr.user_id = ? AND mr.status = 'read' " +
                    "WHERE m.sender_id = ? AND m.receiver_id = ? " +
                    "AND mr.receipt_id IS NULL AND m.is_deleted = false";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setInt(2, fromUserId);
            stmt.setInt(3, userId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }
    
    /**
     * Get offline messages (messages received while user was offline)
     */
    public List<Message> getOfflineMessages(int userId, LocalDateTime since) throws SQLException {
        String sql = "SELECT m.*, u.username as sender_username FROM messages m " +
                    "JOIN users u ON m.sender_id = u.user_id " +
                    "WHERE m.receiver_id = ? AND m.created_at > ? " +
                    "AND m.is_deleted = false " +
                    "ORDER BY m.created_at ASC";
        
        List<Message> messages = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setTimestamp(2, Timestamp.valueOf(since));
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    messages.add(mapResultSetToMessage(rs));
                }
            }
        }
        return messages;
    }
    
    /**
     * Search messages by content
     */
    public List<Message> searchMessages(int userId, String query, int limit) throws SQLException {
        String sql = "SELECT m.*, u.username as sender_username FROM messages m " +
                    "JOIN users u ON m.sender_id = u.user_id " +
                    "WHERE (m.sender_id = ? OR m.receiver_id = ?) " +
                    "AND m.content ILIKE ? AND m.is_deleted = false " +
                    "ORDER BY m.created_at DESC LIMIT ?";
        
        List<Message> messages = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, userId);
            stmt.setInt(2, userId);
            stmt.setString(3, "%" + query + "%");
            stmt.setInt(4, limit);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    messages.add(mapResultSetToMessage(rs));
                }
            }
        }
        return messages;
    }
    
    /**
     * Map ResultSet to Message object
     */
    private Message mapResultSetToMessage(ResultSet rs) throws SQLException {
        Message message = new Message();
        message.setMessageId(rs.getInt("message_id"));
        message.setSenderId(rs.getInt("sender_id"));
        message.setReceiverId(rs.getInt("receiver_id"));
        message.setType(MessageType.valueOf(rs.getString("message_type").toUpperCase()));
        message.setContent(rs.getString("content"));
        
        Integer mediaId = (Integer) rs.getObject("media_id");
        message.setMediaId(mediaId);
        
        message.setTimestamp(rs.getTimestamp("created_at").toLocalDateTime());
        
        Timestamp editedAt = rs.getTimestamp("edited_at");
        if (editedAt != null) {
            message.setEditedAt(editedAt.toLocalDateTime());
        }
        
        message.setDeleted(rs.getBoolean("is_deleted"));
        message.setSenderUsername(rs.getString("sender_username"));
        
        return message;
    }
}