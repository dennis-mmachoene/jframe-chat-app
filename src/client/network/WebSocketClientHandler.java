package client.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import common.model.Message;
import common.protocol.Protocol;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.net.URI;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * WebSocket client for real-time messaging
 */
public class WebSocketClientHandler extends WebSocketClient {
    
    private final ObjectMapper objectMapper;
    private MessageListener messageListener;
    private ConnectionListener connectionListener;
    private CountDownLatch connectLatch;
    private boolean isAuthenticated = false;
    
    public interface MessageListener {
        void onMessageReceived(Message message);
        void onTypingStarted(int userId);
        void onTypingStopped(int userId);
        void onPresenceUpdate(int userId, boolean isOnline);
        void onMessageDelivered(int messageId);
        void onMessageRead(int messageId);
    }
    
    public interface ConnectionListener {
        void onConnected();
        void onDisconnected();
        void onError(String error);
    }
    
    public WebSocketClientHandler(String serverUri) throws Exception {
        super(new URI(serverUri));
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.connectLatch = new CountDownLatch(1);
    }
    
    @Override
    public void onOpen(ServerHandshake handshake) {
        System.out.println("✓ WebSocket connected");
        connectLatch.countDown();
        if (connectionListener != null) {
            connectionListener.onConnected();
        }
    }
    
    @Override
    public void onMessage(String message) {
        try {
            Protocol protocol = objectMapper.readValue(message, Protocol.class);
            handleProtocol(protocol);
        } catch (Exception e) {
            System.err.println("Error processing WebSocket message: " + e.getMessage());
        }
    }
    
    @Override
    public void onClose(int code, String reason, boolean remote) {
        System.out.println("✓ WebSocket disconnected: " + reason);
        isAuthenticated = false;
        if (connectionListener != null) {
            connectionListener.onDisconnected();
        }
    }
    
    @Override
    public void onError(Exception ex) {
        System.err.println("WebSocket error: " + ex.getMessage());
        if (connectionListener != null) {
            connectionListener.onError(ex.getMessage());
        }
    }
    
    /**
     * Wait for connection to be established
     */
    public boolean waitForConnection(int timeoutSeconds) {
        try {
            return connectLatch.await(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            return false;
        }
    }
    
    /**
     * Authenticate with server
     */
    public void authenticate(String accessToken) {
        Protocol request = new Protocol(Protocol.Action.PRESENCE_ONLINE);
        request.setToken(accessToken);
        sendProtocol(request);
    }
    
    /**
     * Send message
     */
    public void sendMessage(int receiverId, String content, Message.MessageType type, Integer mediaId) {
        Protocol request = new Protocol(Protocol.Action.MESSAGE_SEND);
        request.put("receiverId", receiverId);
        request.put("content", content);
        request.put("messageType", type.name());
        if (mediaId != null) {
            request.put("mediaId", mediaId);
        }
        sendProtocol(request);
    }
    
    /**
     * Send typing indicator
     */
    public void sendTypingStart(int receiverId) {
        Protocol request = new Protocol(Protocol.Action.TYPING_START);
        request.put("receiverId", receiverId);
        sendProtocol(request);
    }
    
    /**
     * Stop typing indicator
     */
    public void sendTypingStop(int receiverId) {
        Protocol request = new Protocol(Protocol.Action.TYPING_STOP);
        request.put("receiverId", receiverId);
        sendProtocol(request);
    }
    
    /**
     * Mark message as delivered
     */
    public void markAsDelivered(int messageId) {
        Protocol request = new Protocol(Protocol.Action.MESSAGE_DELIVERED);
        request.put("messageId", messageId);
        sendProtocol(request);
    }
    
    /**
     * Mark message as read
     */
    public void markAsRead(int messageId) {
        Protocol request = new Protocol(Protocol.Action.MESSAGE_READ);
        request.put("messageId", messageId);
        sendProtocol(request);
    }
    
    /**
     * Handle incoming protocol messages
     */
    private void handleProtocol(Protocol protocol) {
        if (messageListener == null) return;
        
        switch (protocol.getAction()) {
            case PRESENCE_ONLINE:
                isAuthenticated = protocol.isSuccess();
                if (isAuthenticated) {
                    System.out.println("✓ Authenticated with WebSocket server");
                }
                break;
                
            case MESSAGE_SEND:
                handleIncomingMessage(protocol);
                break;
                
            case MESSAGE_DELIVERED:
                Integer deliveredMsgId = protocol.getInt("messageId");
                if (deliveredMsgId != null) {
                    messageListener.onMessageDelivered(deliveredMsgId);
                }
                break;
                
            case MESSAGE_READ:
                Integer readMsgId = protocol.getInt("messageId");
                if (readMsgId != null) {
                    messageListener.onMessageRead(readMsgId);
                }
                break;
                
            case TYPING_START:
                Integer typingUserId = protocol.getInt("userId");
                if (typingUserId != null) {
                    messageListener.onTypingStarted(typingUserId);
                }
                break;
                
            case TYPING_STOP:
                Integer stoppedUserId = protocol.getInt("userId");
                if (stoppedUserId != null) {
                    messageListener.onTypingStopped(stoppedUserId);
                }
                break;
                
            case PRESENCE_ONLINE:
            case PRESENCE_OFFLINE:
                handlePresenceUpdate(protocol);
                break;
                
            case PONG:
                // Keep-alive response
                break;
                
            default:
                System.out.println("Unhandled protocol action: " + protocol.getAction());
        }
    }
    
    private void handleIncomingMessage(Protocol protocol) {
        try {
            Object messageObj = protocol.get("message");
            if (messageObj instanceof Message) {
                Message message = (Message) messageObj;
                messageListener.onMessageReceived(message);
            } else {
                // Convert from map if needed
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> msgMap = (java.util.Map<String, Object>) messageObj;
                Message message = convertMapToMessage(msgMap);
                if (message != null) {
                    messageListener.onMessageReceived(message);
                }
            }
        } catch (Exception e) {
            System.err.println("Error handling incoming message: " + e.getMessage());
        }
    }
    
    private void handlePresenceUpdate(Protocol protocol) {
        Integer userId = protocol.getInt("userId");
        boolean isOnline = protocol.getAction() == Protocol.Action.PRESENCE_ONLINE;
        
        if (userId != null) {
            messageListener.onPresenceUpdate(userId, isOnline);
        }
    }
    
    private Message convertMapToMessage(java.util.Map<String, Object> map) {
        try {
            String json = objectMapper.writeValueAsString(map);
            return objectMapper.readValue(json, Message.class);
        } catch (Exception e) {
            System.err.println("Error converting map to message: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Send protocol message
     */
    private void sendProtocol(Protocol protocol) {
        try {
            String json = objectMapper.writeValueAsString(protocol);
            send(json);
        } catch (Exception e) {
            System.err.println("Error sending protocol: " + e.getMessage());
        }
    }
    
    // Setters for listeners
    
    public void setMessageListener(MessageListener listener) {
        this.messageListener = listener;
    }
    
    public void setConnectionListener(ConnectionListener listener) {
        this.connectionListener = listener;
    }
    
    public boolean isAuthenticated() {
        return isAuthenticated && isOpen();
    }
}