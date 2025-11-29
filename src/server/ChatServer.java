package server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import common.dto.AuthResponse;
import common.model.Message;
import common.model.User;
import common.model.FriendRequest;
import common.protocol.Protocol;
import server.config.DatabaseConfig;
import server.service.*;
import server.websocket.ChatWebSocketServer;

import java.io.*;
import java.net.*;
import java.util.List;
import java.util.concurrent.*;

/**
 * Main chat server handling REST-like protocol over TCP and WebSocket
 */
public class ChatServer {
    private static final int PORT = 5555;
    private static final int WEBSOCKET_PORT = 5556;
    
    private final AuthService authService;
    private final MessageService messageService;
    private final FriendService friendService;
    private final MediaService mediaService;
    private final ObjectMapper objectMapper;
    private final ExecutorService threadPool;
    private ChatWebSocketServer webSocketServer;
    
    public ChatServer() {
        this.authService = new AuthService();
        this.messageService = new MessageService();
        this.friendService = new FriendService();
        this.mediaService = new MediaService();
        
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        this.threadPool = Executors.newFixedThreadPool(50);
    }
    
    public void start() {
        System.out.println("=================================");
        System.out.println("    CHAT SERVER STARTING...     ");
        System.out.println("=================================");
        
        // Test database connection
        if (!DatabaseConfig.getInstance().testConnection()) {
            System.err.println("✗ Database connection failed. Please check your configuration.");
            System.exit(1);
        }
        
        // Start WebSocket server
        startWebSocketServer();
        
        // Start TCP server for REST-like operations
        startTCPServer();
    }
    
    private void startWebSocketServer() {
        try {
            webSocketServer = new ChatWebSocketServer(WEBSOCKET_PORT);
            webSocketServer.start();
            System.out.println("✓ WebSocket server running on port " + WEBSOCKET_PORT);
        } catch (Exception e) {
            System.err.println("✗ Failed to start WebSocket server: " + e.getMessage());
            System.exit(1);
        }
    }
    
    private void startTCPServer() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("✓ TCP server running on port " + PORT);
            System.out.println("✓ Waiting for clients...\n");
            
            while (true) {
                Socket clientSocket = serverSocket.accept();
                threadPool.execute(() -> handleClient(clientSocket));
            }
        } catch (IOException e) {
            System.err.println("✗ Server error: " + e.getMessage());
        }
    }
    
    private void handleClient(Socket socket) {
        try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            
            // Read request
            Protocol request = (Protocol) in.readObject();
            
            // Process request
            Protocol response = processRequest(request);
            
            // Send response
            out.writeObject(response);
            out.flush();
            
        } catch (Exception e) {
            System.err.println("Error handling client: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }
    
    private Protocol processRequest(Protocol request) {
        try {
            switch (request.getAction()) {
                case AUTH_REGISTER:
                    return handleRegister(request);
                    
                case AUTH_LOGIN:
                    return handleLogin(request);
                    
                case AUTH_LOGOUT:
                    return handleLogout(request);
                    
                case AUTH_REFRESH_TOKEN:
                    return handleRefreshToken(request);
                    
                case USER_UPDATE_PROFILE:
                    return handleUpdateProfile(request);
                    
                case USER_SEARCH:
                    return handleUserSearch(request);
                    
                case FRIEND_REQUEST_SEND:
                    return handleFriendRequestSend(request);
                    
                case FRIEND_REQUEST_ACCEPT:
                    return handleFriendRequestAccept(request);
                    
                case FRIEND_REQUEST_REJECT:
                    return handleFriendRequestReject(request);
                    
                case FRIEND_LIST:
                    return handleFriendList(request);
                    
                case MESSAGE_HISTORY:
                    return handleMessageHistory(request);
                    
                case MEDIA_UPLOAD_START:
                    return handleMediaUploadStart(request);
                    
                case MEDIA_UPLOAD_CHUNK:
                    return handleMediaUploadChunk(request);
                    
                case MEDIA_UPLOAD_COMPLETE:
                    return handleMediaUploadComplete(request);
                    
                case MEDIA_DOWNLOAD:
                    return handleMediaDownload(request);
                    
                default:
                    return Protocol.error(request.getAction(), "Unknown action");
            }
        } catch (Exception e) {
            System.err.println("Error processing request: " + e.getMessage());
            return Protocol.error(request.getAction(), "Server error: " + e.getMessage());
        }
    }
    
    // Authentication handlers
    
    private Protocol handleRegister(Protocol request) {
        String email = request.getString("email");
        String username = request.getString("username");
        String password = request.getString("password");
        
        AuthResponse authResponse = authService.register(email, username, password);
        
        Protocol response = authResponse.isSuccess() ? 
            Protocol.success(Protocol.Action.AUTH_REGISTER) :
            Protocol.error(Protocol.Action.AUTH_REGISTER, authResponse.getMessage());
        
        if (authResponse.isSuccess()) {
            response.put("user", authResponse.getUser());
            response.put("accessToken", authResponse.getAccessToken());
            response.put("refreshToken", authResponse.getRefreshToken());
            response.put("expiresIn", authResponse.getExpiresIn());
        }
        
        return response;
    }
    
    private Protocol handleLogin(Protocol request) {
        String email = request.getString("email");
        String password = request.getString("password");
        
        AuthResponse authResponse = authService.login(email, password);
        
        Protocol response = authResponse.isSuccess() ? 
            Protocol.success(Protocol.Action.AUTH_LOGIN) :
            Protocol.error(Protocol.Action.AUTH_LOGIN, authResponse.getMessage());
        
        if (authResponse.isSuccess()) {
            response.put("user", authResponse.getUser());
            response.put("accessToken", authResponse.getAccessToken());
            response.put("refreshToken", authResponse.getRefreshToken());
            response.put("expiresIn", authResponse.getExpiresIn());
        }
        
        return response;
    }
    
    private Protocol handleLogout(Protocol request) {
        String refreshToken = request.getString("refreshToken");
        boolean success = authService.logout(refreshToken);
        
        return success ? 
            Protocol.success(Protocol.Action.AUTH_LOGOUT) :
            Protocol.error(Protocol.Action.AUTH_LOGOUT, "Logout failed");
    }
    
    private Protocol handleRefreshToken(Protocol request) {
        String refreshToken = request.getString("refreshToken");
        
        AuthResponse authResponse = authService.refreshToken(refreshToken);
        
        Protocol response = authResponse.isSuccess() ? 
            Protocol.success(Protocol.Action.AUTH_REFRESH_TOKEN) :
            Protocol.error(Protocol.Action.AUTH_REFRESH_TOKEN, authResponse.getMessage());
        
        if (authResponse.isSuccess()) {
            response.put("accessToken", authResponse.getAccessToken());
            response.put("expiresIn", authResponse.getExpiresIn());
        }
        
        return response;
    }
    
    // User handlers
    
    private Protocol handleUpdateProfile(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            // Implementation for profile update
            return Protocol.success(Protocol.Action.USER_UPDATE_PROFILE);
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleUserSearch(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            String query = request.getString("query");
            List<User> users = friendService.searchUsers(query);
            
            Protocol response = Protocol.success(Protocol.Action.USER_SEARCH);
            response.put("users", users);
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    // Friend handlers
    
    private Protocol handleFriendRequestSend(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            String receiverEmail = request.getString("receiverEmail");
            FriendRequest friendRequest = friendService.sendFriendRequestByEmail(userId, receiverEmail);
            
            Protocol response = Protocol.success(Protocol.Action.FRIEND_REQUEST_SEND);
            response.put("request", friendRequest);
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleFriendRequestAccept(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer requestId = request.getInt("requestId");
            boolean success = friendService.acceptFriendRequest(requestId, userId);
            
            return success ? 
                Protocol.success(Protocol.Action.FRIEND_REQUEST_ACCEPT) :
                Protocol.error(Protocol.Action.FRIEND_REQUEST_ACCEPT, "Failed to accept request");
                
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleFriendRequestReject(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer requestId = request.getInt("requestId");
            boolean success = friendService.rejectFriendRequest(requestId, userId);
            
            return success ? 
                Protocol.success(Protocol.Action.FRIEND_REQUEST_REJECT) :
                Protocol.error(Protocol.Action.FRIEND_REQUEST_REJECT, "Failed to reject request");
                
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleFriendList(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            List<User> friends = friendService.getFriendsWithPresence(userId);
            List<FriendRequest> pendingRequests = friendService.getPendingRequests(userId);
            
            Protocol response = Protocol.success(Protocol.Action.FRIEND_LIST);
            response.put("friends", friends);
            response.put("pendingRequests", pendingRequests);
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    // Message handlers
    
    private Protocol handleMessageHistory(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer otherUserId = request.getInt("otherUserId");
            Integer limit = request.getInt("limit");
            Integer offset = request.getInt("offset");
            
            if (limit == null) limit = 50;
            if (offset == null) offset = 0;
            
            List<Message> messages = messageService.getConversation(userId, otherUserId, limit, offset);
            
            Protocol response = Protocol.success(Protocol.Action.MESSAGE_HISTORY);
            response.put("messages", messages);
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    // Media handlers
    
    private Protocol handleMediaUploadStart(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            String fileName = request.getString("fileName");
            String fileType = request.getString("fileType");
            Long fileSize = request.getLong("fileSize");
            String mimeType = request.getString("mimeType");
            
            common.model.MediaFile media = mediaService.initializeUpload(
                userId, fileName, fileType, fileSize, mimeType);
            
            Protocol response = Protocol.success(Protocol.Action.MEDIA_UPLOAD_START);
            response.put("mediaId", media.getMediaId());
            response.put("chunkSize", MediaService.getChunkSize());
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleMediaUploadChunk(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer mediaId = request.getInt("mediaId");
            String chunkData = request.getString("chunkData");
            Integer chunkIndex = request.getInt("chunkIndex");
            
            boolean success = mediaService.uploadChunk(mediaId, chunkData, chunkIndex);
            
            Protocol response = success ? 
                Protocol.success(Protocol.Action.MEDIA_UPLOAD_CHUNK) :
                Protocol.error(Protocol.Action.MEDIA_UPLOAD_CHUNK, "Failed to upload chunk");
            
            if (success) {
                double progress = mediaService.getUploadProgress(mediaId);
                response.put("progress", progress);
            }
            
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleMediaUploadComplete(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer mediaId = request.getInt("mediaId");
            String thumbnailData = request.getString("thumbnailData");
            Integer duration = request.getInt("duration");
            
            boolean success = mediaService.completeUpload(mediaId, thumbnailData, duration);
            
            return success ? 
                Protocol.success(Protocol.Action.MEDIA_UPLOAD_COMPLETE) :
                Protocol.error(Protocol.Action.MEDIA_UPLOAD_COMPLETE, "Failed to complete upload");
                
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    private Protocol handleMediaDownload(Protocol request) {
        try {
            Integer userId = validateToken(request);
            if (userId == null) {
                return Protocol.error(request.getAction(), "Invalid token");
            }
            
            Integer mediaId = request.getInt("mediaId");
            common.model.MediaFile media = mediaService.getMedia(mediaId);
            
            if (media == null) {
                return Protocol.error(Protocol.Action.MEDIA_DOWNLOAD, "Media not found");
            }
            
            Protocol response = Protocol.success(Protocol.Action.MEDIA_DOWNLOAD);
            response.put("media", media);
            return response;
            
        } catch (Exception e) {
            return Protocol.error(request.getAction(), e.getMessage());
        }
    }
    
    // Helper methods
    
    private Integer validateToken(Protocol request) {
        String token = request.getToken();
        return authService.validateAccessToken(token);
    }
    
    public static void main(String[] args) {
        ChatServer server = new ChatServer();
        server.start();
    }
}