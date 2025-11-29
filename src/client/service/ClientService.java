package client.service;

import client.network.NetworkClient;
import client.network.WebSocketClientHandler;
import common.dto.AuthResponse;
import common.model.Message;
import common.model.User;
import common.model.FriendRequest;
import common.protocol.Protocol;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Client service coordinating network operations
 */
public class ClientService {
    private final NetworkClient networkClient;
    private WebSocketClientHandler webSocketClient;
    
    private String accessToken;
    private String refreshToken;
    private User currentUser;
    private List<User> friends;
    private List<FriendRequest> pendingRequests;
    
    // Listeners
    private AuthListener authListener;
    private MessageListener messageListener;
    private FriendListener friendListener;
    
    public interface AuthListener {
        void onLoginSuccess(User user);
        void onLoginFailed(String error);
        void onLogout();
    }
    
    public interface MessageListener {
        void onMessageReceived(Message message);
        void onMessageSent(Message message);
        void onTypingStarted(int userId);
        void onTypingStopped(int userId);
    }
    
    public interface FriendListener {
        void onFriendsUpdated(List<User> friends);
        void onFriendRequestReceived(FriendRequest request);
        void onPresenceUpdate(int userId, boolean isOnline);
    }
    
    public ClientService(String serverHost, int serverPort, int websocketPort) {
        this.networkClient = new NetworkClient(serverHost, serverPort);
        this.friends = new ArrayList<>();
        this.pendingRequests = new ArrayList<>();
    }
    
    /**
     * Register new user
     */
    public boolean register(String email, String username, String password) {
        try {
            Protocol response = networkClient.register(email, username, password);
            
            if (response.isSuccess()) {
                handleAuthSuccess(response);
                return true;
            } else {
                if (authListener != null) {
                    authListener.onLoginFailed(response.getErrorMessage());
                }
                return false;
            }
        } catch (IOException e) {
            if (authListener != null) {
                authListener.onLoginFailed("Connection error: " + e.getMessage());
            }
            return false;
        }
    }
    
    /**
     * Login user
     */
    public boolean login(String email, String password) {
        try {
            Protocol response = networkClient.login(email, password);
            
            if (response.isSuccess()) {
                handleAuthSuccess(response);
                return true;
            } else {
                if (authListener != null) {
                    authListener.onLoginFailed(response.getErrorMessage());
                }
                return false;
            }
        } catch (IOException e) {
            if (authListener != null) {
                authListener.onLoginFailed("Connection error: " + e.getMessage());
            }
            return false;
        }
    }
    
    /**
     * Logout user
     */
    public void logout() {
        try {
            if (webSocketClient != null && webSocketClient.isOpen()) {
                webSocketClient.close();
            }
            
            if (refreshToken != null) {
                networkClient.logout(refreshToken);
            }
            
            accessToken = null;
            refreshToken = null;
            currentUser = null;
            friends.clear();
            
            if (authListener != null) {
                authListener.onLogout();
            }
        } catch (IOException e) {
            System.err.println("Logout error: " + e.getMessage());
        }
    }
    
    /**
     * Handle successful authentication
     */
    private void handleAuthSuccess(Protocol response) {
        // Extract tokens and user
        this.accessToken = (String) response.get("accessToken");
        this.refreshToken = (String) response.get("refreshToken");
        this.currentUser = (User) response.get("user");
        
        // Connect WebSocket
        connectWebSocket();
        
        // Load friends
        loadFriends();
        
        if (authListener != null) {
            authListener.onLoginSuccess(currentUser);
        }
    }
    
    /**
     * Connect to WebSocket server
     */
    private void connectWebSocket() {
        try {
            String wsUri = "ws://localhost:5556"; // Use configured host/port in production
            webSocketClient = new WebSocketClientHandler(wsUri);
            
            // Set up listeners
            webSocketClient.setMessageListener(new WebSocketClientHandler.MessageListener() {
                @Override
                public void onMessageReceived(Message message) {
                    if (messageListener != null) {
                        messageListener.onMessageReceived(message);
                    }
                }
                
                @Override
                public void onTypingStarted(int userId) {
                    if (messageListener != null) {
                        messageListener.onTypingStarted(userId);
                    }
                }
                
                @Override
                public void onTypingStopped(int userId) {
                    if (messageListener != null) {
                        messageListener.onTypingStopped(userId);
                    }
                }
                
                @Override
                public void onPresenceUpdate(int userId, boolean isOnline) {
                    updateFriendPresence(userId, isOnline);
                    if (friendListener != null) {
                        friendListener.onPresenceUpdate(userId, isOnline);
                    }
                }
                
                @Override
                public void onMessageDelivered(int messageId) {
                    // Handle delivery receipt
                }
                
                @Override
                public void onMessageRead(int messageId) {
                    // Handle read receipt
                }
            });
            
            webSocketClient.setConnectionListener(new WebSocketClientHandler.ConnectionListener() {
                @Override
                public void onConnected() {
                    System.out.println("✓ WebSocket connected");
                    webSocketClient.authenticate(accessToken);
                }
                
                @Override
                public void onDisconnected() {
                    System.out.println("✓ WebSocket disconnected");
                }
                
                @Override
                public void onError(String error) {
                    System.err.println("WebSocket error: " + error);
                }
            });
            
            webSocketClient.connect();
            
        } catch (Exception e) {
            System.err.println("Error connecting WebSocket: " + e.getMessage());
        }
    }
    
    /**
     * Send message
     */
    public void sendMessage(int receiverId, String content, Message.MessageType type, Integer mediaId) {
        if (webSocketClient != null && webSocketClient.isAuthenticated()) {
            webSocketClient.sendMessage(receiverId, content, type, mediaId);
        }
    }
    
    /**
     * Load friend list
     */
    public void loadFriends() {
        try {
            Protocol response = networkClient.getFriendList(accessToken);
            
            if (response.isSuccess()) {
                @SuppressWarnings("unchecked")
                List<User> friendList = (List<User>) response.get("friends");
                if (friendList != null) {
                    this.friends = friendList;
                    
                    if (friendListener != null) {
                        friendListener.onFriendsUpdated(friends);
                    }
                }
                
                @SuppressWarnings("unchecked")
                List<FriendRequest> requests = (List<FriendRequest>) response.get("pendingRequests");
                if (requests != null) {
                    this.pendingRequests = requests;
                }
            }
        } catch (IOException e) {
            System.err.println("Error loading friends: " + e.getMessage());
        }
    }
    
    /**
     * Send friend request
     */
    public boolean sendFriendRequest(String receiverEmail) {
        try {
            Protocol response = networkClient.sendFriendRequest(accessToken, receiverEmail);
            return response.isSuccess();
        } catch (IOException e) {
            System.err.println("Error sending friend request: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Accept friend request
     */
    public boolean acceptFriendRequest(int requestId) {
        try {
            Protocol response = networkClient.acceptFriendRequest(accessToken, requestId);
            if (response.isSuccess()) {
                loadFriends(); // Reload friend list
                return true;
            }
            return false;
        } catch (IOException e) {
            System.err.println("Error accepting friend request: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Reject friend request
     */
    public boolean rejectFriendRequest(int requestId) {
        try {
            Protocol response = networkClient.rejectFriendRequest(accessToken, requestId);
            return response.isSuccess();
        } catch (IOException e) {
            System.err.println("Error rejecting friend request: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Get message history
     */
    public List<Message> getMessageHistory(int otherUserId, int limit) {
        try {
            Protocol response = networkClient.getMessageHistory(accessToken, otherUserId, limit, 0);
            
            if (response.isSuccess()) {
                @SuppressWarnings("unchecked")
                List<Message> messages = (List<Message>) response.get("messages");
                return messages != null ? messages : new ArrayList<>();
            }
        } catch (IOException e) {
            System.err.println("Error loading messages: " + e.getMessage());
        }
        return new ArrayList<>();
    }
    
    /**
     * Update friend presence
     */
    private void updateFriendPresence(int userId, boolean isOnline) {
        for (User friend : friends) {
            if (friend.getUserId() == userId) {
                friend.setOnline(isOnline);
                break;
            }
        }
    }
    
    /**
     * Send typing indicator
     */
    public void sendTypingStart(int receiverId) {
        if (webSocketClient != null && webSocketClient.isAuthenticated()) {
            webSocketClient.sendTypingStart(receiverId);
        }
    }
    
    public void sendTypingStop(int receiverId) {
        if (webSocketClient != null && webSocketClient.isAuthenticated()) {
            webSocketClient.sendTypingStop(receiverId);
        }
    }
    
    // Getters
    
    public User getCurrentUser() {
        return currentUser;
    }
    
    public List<User> getFriends() {
        return friends;
    }
    
    public List<FriendRequest> getPendingRequests() {
        return pendingRequests;
    }
    
    public boolean isConnected() {
        return webSocketClient != null && webSocketClient.isAuthenticated();
    }
    
    // Setters for listeners
    
    public void setAuthListener(AuthListener listener) {
        this.authListener = listener;
    }
    
    public void setMessageListener(MessageListener listener) {
        this.messageListener = listener;
    }
    
    public void setFriendListener(FriendListener listener) {
        this.friendListener = listener;
    }
}