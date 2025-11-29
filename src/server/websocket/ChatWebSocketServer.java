package server.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import common.model.Message;
import common.protocol.Protocol;
import server.service.AuthService;
import server.service.MessageService;
import server.dao.UserDAO;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket server for real-time messaging
 */
public class ChatWebSocketServer extends WebSocketServer {
    
    private final Map<Integer, WebSocket> userConnections;
    private final Map<WebSocket, Integer> socketToUser;
    private final Map<WebSocket, Long> lastActivity;
    private final ObjectMapper objectMapper;
    private final AuthService authService;
    private final MessageService messageService;
    private final UserDAO userDAO;
    
    private static final long PING_INTERVAL = 30000; // 30 seconds
    
    public ChatWebSocketServer(int port) {
        super(new InetSocketAddress(port));
        this.userConnections = new ConcurrentHashMap<>();
        this.socketToUser = new ConcurrentHashMap<>();
        this.lastActivity = new ConcurrentHashMap<>();
        
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        this.authService = new AuthService();
        this.messageService = new MessageService();
        this.userDAO = new UserDAO();
        
        // Start ping thread
        startPingThread();
    }
    
    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("✓ New WebSocket connection from: " + conn.getRemoteSocketAddress());
        lastActivity.put(conn, System.currentTimeMillis());
    }
    
    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        Integer userId = socketToUser.remove(conn);
        if (userId != null) {
            userConnections.remove(userId);
            lastActivity.remove(conn);
            
            // Update user presence to offline
            try {
                userDAO.updatePresence(userId, false);
                
                // Notify friends about offline status
                broadcastPresenceUpdate(userId, false);
                
                System.out.println("✓ User " + userId + " disconnected");
            } catch (SQLException e) {
                System.err.println("Error updating presence: " + e.getMessage());
            }
        }
    }
    
    @Override
    public void onMessage(WebSocket conn, String message) {
        lastActivity.put(conn, System.currentTimeMillis());
        
        try {
            Protocol request = objectMapper.readValue(message, Protocol.class);
            handleProtocol(conn, request);
            
        } catch (Exception e) {
            System.err.println("Error processing message: " + e.getMessage());
            sendError(conn, "Invalid message format");
        }
    }
    
    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.err.println("WebSocket error: " + ex.getMessage());
        if (conn != null) {
            Integer userId = socketToUser.get(conn);
            System.err.println("Error on connection for user: " + userId);
        }
    }
    
    @Override
    public void onStart() {
        System.out.println("✓ WebSocket server started on port " + getPort());
    }
    
    /**
     * Handle protocol messages
     */
    private void handleProtocol(WebSocket conn, Protocol request) {
        try {
            switch (request.getAction()) {
                case PRESENCE_ONLINE:
                    handlePresenceOnline(conn, request);
                    break;
                    
                case MESSAGE_SEND:
                    handleMessageSend(conn, request);
                    break;
                    
                case MESSAGE_DELIVERED:
                    handleMessageDelivered(conn, request);
                    break;
                    
                case MESSAGE_READ:
                    handleMessageRead(conn, request);
                    break;
                    
                case TYPING_START:
                    handleTypingStart(conn, request);
                    break;
                    
                case TYPING_STOP:
                    handleTypingStop(conn, request);
                    break;
                    
                case PING:
                    handlePing(conn, request);
                    break;
                    
                default:
                    sendError(conn, "Unknown action: " + request.getAction());
            }
        } catch (Exception e) {
            System.err.println("Error handling protocol: " + e.getMessage());
            sendError(conn, "Error processing request: " + e.getMessage());
        }
    }
    
    /**
     * Handle user coming online
     */
    private void handlePresenceOnline(WebSocket conn, Protocol request) {
        try {
            // Validate token
            String token = request.getToken();
            Integer userId = authService.validateAccessToken(token);
            
            if (userId == null) {
                sendError(conn, "Invalid or expired token");
                conn.close();
                return;
            }
            
            // Register connection
            userConnections.put(userId, conn);
            socketToUser.put(conn, userId);
            
            // Update presence in database
            userDAO.updatePresence(userId, true);
            
            // Send confirmation
            Protocol response = Protocol.success(Protocol.Action.PRESENCE_ONLINE);
            response.put("userId", userId);
            send(conn, response);
            
            // Notify friends about online status
            broadcastPresenceUpdate(userId, true);
            
            System.out.println("✓ User " + userId + " is now online");
            
        } catch (Exception e) {
            System.err.println("Error handling presence: " + e.getMessage());
            sendError(conn, "Failed to update presence");
        }
    }
    
    /**
     * Handle message send
     */
    private void handleMessageSend(WebSocket conn, Protocol request) {
        try {
            Integer senderId = socketToUser.get(conn);
            if (senderId == null) {
                sendError(conn, "Not authenticated");
                return;
            }
            
            // Extract message data
            Integer receiverId = request.getInt("receiverId");
            String content = request.getString("content");
            String messageType = request.getString("messageType");
            Integer mediaId = request.getInt("mediaId");
            
            if (receiverId == null) {
                sendError(conn, "Receiver ID is required");
                return;
            }
            
            // Create message
            Message message = new Message();
            message.setSenderId(senderId);
            message.setReceiverId(receiverId);
            message.setContent(content);
            message.setType(Message.MessageType.valueOf(messageType != null ? messageType : "TEXT"));
            message.setMediaId(mediaId);
            
            // Save message
            Message savedMessage = messageService.sendMessage(message);
            
            if (savedMessage != null) {
                // Send to receiver if online
                WebSocket receiverConn = userConnections.get(receiverId);
                if (receiverConn != null && receiverConn.isOpen()) {
                    Protocol notification = new Protocol(Protocol.Action.MESSAGE_SEND);
                    notification.put("message", savedMessage);
                    send(receiverConn, notification);
                    
                    // Auto-mark as delivered
                    messageService.markAsDelivered(savedMessage.getMessageId(), receiverId);
                }
                
                // Send confirmation to sender
                Protocol response = Protocol.success(Protocol.Action.MESSAGE_SEND);
                response.put("message", savedMessage);
                send(conn, response);
            }
            
        } catch (SQLException e) {
            System.err.println("Error sending message: " + e.getMessage());
            sendError(conn, "Failed to send message: " + e.getMessage());
        }
    }
    
    /**
     * Handle message delivered receipt
     */
    private void handleMessageDelivered(WebSocket conn, Protocol request) {
        try {
            Integer userId = socketToUser.get(conn);
            Integer messageId = request.getInt("messageId");
            
            if (messageId == null) {
                sendError(conn, "Message ID is required");
                return;
            }
            
            messageService.markAsDelivered(messageId, userId);
            
            // Notify sender
            Message message = messageService.getConversation(userId, userId, 1, 0).stream()
                .filter(m -> m.getMessageId() == messageId)
                .findFirst()
                .orElse(null);
            
            if (message != null) {
                WebSocket senderConn = userConnections.get(message.getSenderId());
                if (senderConn != null && senderConn.isOpen()) {
                    Protocol notification = new Protocol(Protocol.Action.MESSAGE_DELIVERED);
                    notification.put("messageId", messageId);
                    notification.put("userId", userId);
                    send(senderConn, notification);
                }
            }
            
        } catch (SQLException e) {
            System.err.println("Error marking delivered: " + e.getMessage());
        }
    }
    
    /**
     * Handle message read receipt
     */
    private void handleMessageRead(WebSocket conn, Protocol request) {
        try {
            Integer userId = socketToUser.get(conn);
            Integer messageId = request.getInt("messageId");
            
            if (messageId == null) {
                sendError(conn, "Message ID is required");
                return;
            }
            
            messageService.markAsRead(messageId, userId);
            
            // Notify sender (implementation similar to delivered)
            
        } catch (SQLException e) {
            System.err.println("Error marking read: " + e.getMessage());
        }
    }
    
    /**
     * Handle typing indicator start
     */
    private void handleTypingStart(WebSocket conn, Protocol request) {
        Integer senderId = socketToUser.get(conn);
        Integer receiverId = request.getInt("receiverId");
        
        if (receiverId != null) {
            WebSocket receiverConn = userConnections.get(receiverId);
            if (receiverConn != null && receiverConn.isOpen()) {
                Protocol notification = new Protocol(Protocol.Action.TYPING_START);
                notification.put("userId", senderId);
                send(receiverConn, notification);
            }
        }
    }
    
    /**
     * Handle typing indicator stop
     */
    private void handleTypingStop(WebSocket conn, Protocol request) {
        Integer senderId = socketToUser.get(conn);
        Integer receiverId = request.getInt("receiverId");
        
        if (receiverId != null) {
            WebSocket receiverConn = userConnections.get(receiverId);
            if (receiverConn != null && receiverConn.isOpen()) {
                Protocol notification = new Protocol(Protocol.Action.TYPING_STOP);
                notification.put("userId", senderId);
                send(receiverConn, notification);
            }
        }
    }
    
    /**
     * Handle ping
     */
    private void handlePing(WebSocket conn, Protocol request) {
        Protocol response = new Protocol(Protocol.Action.PONG);
        send(conn, response);
    }
    
    /**
     * Broadcast presence update to friends
     */
    private void broadcastPresenceUpdate(int userId, boolean isOnline) {
        try {
            // Get user's friends
            java.util.List<Integer> friendIds = new server.dao.FriendDAO().getFriendIds(userId);
            
            // Send presence update to online friends
            Protocol notification = new Protocol(isOnline ? 
                Protocol.Action.PRESENCE_ONLINE : Protocol.Action.PRESENCE_OFFLINE);
            notification.put("userId", userId);
            
            for (Integer friendId : friendIds) {
                WebSocket friendConn = userConnections.get(friendId);
                if (friendConn != null && friendConn.isOpen()) {
                    send(friendConn, notification);
                }
            }
            
        } catch (SQLException e) {
            System.err.println("Error broadcasting presence: " + e.getMessage());
        }
    }
    
    /**
     * Send protocol message
     */
    private void send(WebSocket conn, Protocol protocol) {
        try {
            String json = objectMapper.writeValueAsString(protocol);
            conn.send(json);
        } catch (Exception e) {
            System.err.println("Error sending message: " + e.getMessage());
        }
    }
    
    /**
     * Send error message
     */
    private void sendError(WebSocket conn, String errorMessage) {
        Protocol error = Protocol.error(Protocol.Action.ERROR, errorMessage);
        send(conn, error);
    }
    
    /**
     * Start ping thread to keep connections alive
     */
    private void startPingThread() {
        Thread pingThread = new Thread(() -> {
            while (!Thread.interrupted()) {
                try {
                    Thread.sleep(PING_INTERVAL);
                    
                    long now = System.currentTimeMillis();
                    Protocol ping = new Protocol(Protocol.Action.PING);
                    
                    for (Map.Entry<WebSocket, Long> entry : lastActivity.entrySet()) {
                        WebSocket conn = entry.getKey();
                        if (conn.isOpen()) {
                            send(conn, ping);
                        }
                    }
                    
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
        pingThread.setDaemon(true);
        pingThread.start();
    }
    
    /**
     * Get connected user count
     */
    public int getConnectedUserCount() {
        return userConnections.size();
    }
    
    /**
     * Check if user is online
     */
    public boolean isUserOnline(int userId) {
        WebSocket conn = userConnections.get(userId);
        return conn != null && conn.isOpen();
    }
}