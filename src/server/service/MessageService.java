package server.service;

import common.model.Message;
import server.dao.MessageDAO;
import server.dao.FriendDAO;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Message service handling message operations and validation
 */
public class MessageService {
    private final MessageDAO messageDAO;
    private final FriendDAO friendDAO;
    
    public MessageService() {
        this.messageDAO = new MessageDAO();
        this.friendDAO = new FriendDAO();
    }
    
    /**
     * Send a message
     */
    public Message sendMessage(Message message) throws SQLException {
        // Validate message
        if (message.getSenderId() == 0 || message.getReceiverId() == 0) {
            throw new SQLException("Invalid sender or receiver");
        }
        
        // Check if users are friends
        if (!friendDAO.areFriends(message.getSenderId(), message.getReceiverId())) {
            throw new SQLException("Cannot send message to non-friend");
        }
        
        // Validate content
        if (message.getContent() == null || message.getContent().trim().isEmpty()) {
            if (message.getMediaId() == null) {
                throw new SQLException("Message content or media is required");
            }
        }
        
        // Save message
        Message saved = messageDAO.saveMessage(message);
        if (saved != null) {
            System.out.println("✓ Message sent from " + message.getSenderId() + " to " + message.getReceiverId());
        }
        
        return saved;
    }
    
    /**
     * Get conversation between two users
     */
    public List<Message> getConversation(int user1Id, int user2Id, int limit, int offset) throws SQLException {
        // Verify friendship
        if (!friendDAO.areFriends(user1Id, user2Id)) {
            throw new SQLException("Users are not friends");
        }
        
        return messageDAO.getConversation(user1Id, user2Id, limit, offset);
    }
    
    /**
     * Mark message as delivered
     */
    public void markAsDelivered(int messageId, int userId) throws SQLException {
        messageDAO.markAsDelivered(messageId, userId);
        System.out.println("✓ Message " + messageId + " marked as delivered to user " + userId);
    }
    
    /**
     * Mark message as read
     */
    public void markAsRead(int messageId, int userId) throws SQLException {
        messageDAO.markAsRead(messageId, userId);
        System.out.println("✓ Message " + messageId + " marked as read by user " + userId);
    }
    
    /**
     * Mark all messages in conversation as read
     */
    public void markConversationAsRead(int userId, int otherUserId) throws SQLException {
        messageDAO.markConversationAsRead(userId, otherUserId);
        System.out.println("✓ Conversation marked as read for user " + userId);
    }
    
    /**
     * Edit message
     */
    public boolean editMessage(int messageId, int userId, String newContent) throws SQLException {
        // Get message to verify ownership
        Message message = messageDAO.getMessageById(messageId);
        if (message == null) {
            throw new SQLException("Message not found");
        }
        
        if (message.getSenderId() != userId) {
            throw new SQLException("Cannot edit message from another user");
        }
        
        if (newContent == null || newContent.trim().isEmpty()) {
            throw new SQLException("Message content cannot be empty");
        }
        
        return messageDAO.updateMessage(messageId, newContent);
    }
    
    /**
     * Delete message
     */
    public boolean deleteMessage(int messageId, int userId) throws SQLException {
        // Get message to verify ownership
        Message message = messageDAO.getMessageById(messageId);
        if (message == null) {
            throw new SQLException("Message not found");
        }
        
        if (message.getSenderId() != userId) {
            throw new SQLException("Cannot delete message from another user");
        }
        
        return messageDAO.deleteMessage(messageId);
    }
    
    /**
     * Get unread message count
     */
    public int getUnreadCount(int userId, int fromUserId) throws SQLException {
        return messageDAO.getUnreadCount(userId, fromUserId);
    }
    
    /**
     * Get offline messages (messages received while user was offline)
     */
    public List<Message> getOfflineMessages(int userId, LocalDateTime since) throws SQLException {
        return messageDAO.getOfflineMessages(userId, since);
    }
    
    /**
     * Search messages
     */
    public List<Message> searchMessages(int userId, String query, int limit) throws SQLException {
        if (query == null || query.trim().isEmpty()) {
            throw new SQLException("Search query cannot be empty");
        }
        
        return messageDAO.searchMessages(userId, query, limit);
    }
}