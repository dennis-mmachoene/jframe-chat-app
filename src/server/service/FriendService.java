package server.service;

import common.model.FriendRequest;
import common.model.User;
import server.dao.FriendDAO;
import server.dao.UserDAO;

import java.sql.SQLException;
import java.util.List;

/**
 * Friend service handling friend relationships and requests
 */
public class FriendService {
    private final FriendDAO friendDAO;
    private final UserDAO userDAO;
    
    public FriendService() {
        this.friendDAO = new FriendDAO();
        this.userDAO = new UserDAO();
    }
    
    /**
     * Send friend request
     */
    public FriendRequest sendFriendRequest(int senderId, int receiverId) throws SQLException {
        // Validate
        if (senderId == receiverId) {
            throw new SQLException("Cannot send friend request to yourself");
        }
        
        // Check if receiver exists
        User receiver = userDAO.findById(receiverId);
        if (receiver == null) {
            throw new SQLException("Receiver not found");
        }
        
        // Send request
        FriendRequest request = friendDAO.sendFriendRequest(senderId, receiverId);
        if (request != null) {
            System.out.println("✓ Friend request sent from " + senderId + " to " + receiverId);
        }
        
        return request;
    }
    
    /**
     * Send friend request by email
     */
    public FriendRequest sendFriendRequestByEmail(int senderId, String receiverEmail) throws SQLException {
        User receiver = userDAO.findByEmail(receiverEmail);
        if (receiver == null) {
            throw new SQLException("User not found with email: " + receiverEmail);
        }
        
        return sendFriendRequest(senderId, receiver.getUserId());
    }
    
    /**
     * Accept friend request
     */
    public boolean acceptFriendRequest(int requestId, int receiverId) throws SQLException {
        boolean accepted = friendDAO.acceptFriendRequest(requestId, receiverId);
        if (accepted) {
            System.out.println("✓ Friend request " + requestId + " accepted");
        }
        return accepted;
    }
    
    /**
     * Reject friend request
     */
    public boolean rejectFriendRequest(int requestId, int receiverId) throws SQLException {
        boolean rejected = friendDAO.rejectFriendRequest(requestId, receiverId);
        if (rejected) {
            System.out.println("✓ Friend request " + requestId + " rejected");
        }
        return rejected;
    }
    
    /**
     * Cancel friend request
     */
    public boolean cancelFriendRequest(int requestId, int senderId) throws SQLException {
        boolean cancelled = friendDAO.cancelFriendRequest(requestId, senderId);
        if (cancelled) {
            System.out.println("✓ Friend request " + requestId + " cancelled");
        }
        return cancelled;
    }
    
    /**
     * Get pending friend requests
     */
    public List<FriendRequest> getPendingRequests(int userId) throws SQLException {
        return friendDAO.getPendingRequests(userId);
    }
    
    /**
     * Get sent friend requests
     */
    public List<FriendRequest> getSentRequests(int userId) throws SQLException {
        return friendDAO.getSentRequests(userId);
    }
    
    /**
     * Check if users are friends
     */
    public boolean areFriends(int user1Id, int user2Id) throws SQLException {
        return friendDAO.areFriends(user1Id, user2Id);
    }
    
    /**
     * Remove friend
     */
    public boolean removeFriend(int userId, int friendId) throws SQLException {
        boolean removed = friendDAO.removeFriend(userId, friendId);
        if (removed) {
            System.out.println("✓ Friendship removed between " + userId + " and " + friendId);
        }
        return removed;
    }
    
    /**
     * Get friends with presence info
     */
    public List<User> getFriendsWithPresence(int userId) throws SQLException {
        return userDAO.getFriendsWithPresence(userId);
    }
    
    /**
     * Get friend count
     */
    public int getFriendCount(int userId) throws SQLException {
        return friendDAO.getFriendCount(userId);
    }
    
    /**
     * Search users by email
     */
    public List<User> searchUsers(String emailQuery) throws SQLException {
        if (emailQuery == null || emailQuery.trim().isEmpty()) {
            throw new SQLException("Search query cannot be empty");
        }
        
        return userDAO.searchByEmail(emailQuery);
    }
}