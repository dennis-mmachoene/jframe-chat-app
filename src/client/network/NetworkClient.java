package client.network;

import common.protocol.Protocol;

import java.io.*;
import java.net.Socket;

/**
 * Network client for REST-like TCP communication with server
 */
public class NetworkClient {
    private final String host;
    private final int port;
    
    public NetworkClient(String host, int port) {
        this.host = host;
        this.port = port;
    }
    
    /**
     * Send request and receive response
     */
    public Protocol sendRequest(Protocol request) throws IOException {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            
            // Send request
            out.writeObject(request);
            out.flush();
            
            // Receive response
            Protocol response = (Protocol) in.readObject();
            return response;
            
        } catch (ClassNotFoundException e) {
            throw new IOException("Invalid response from server", e);
        }
    }
    
    /**
     * Register new user
     */
    public Protocol register(String email, String username, String password) throws IOException {
        Protocol request = new Protocol(Protocol.Action.AUTH_REGISTER);
        request.put("email", email);
        request.put("username", username);
        request.put("password", password);
        
        return sendRequest(request);
    }
    
    /**
     * Login user
     */
    public Protocol login(String email, String password) throws IOException {
        Protocol request = new Protocol(Protocol.Action.AUTH_LOGIN);
        request.put("email", email);
        request.put("password", password);
        
        return sendRequest(request);
    }
    
    /**
     * Logout user
     */
    public Protocol logout(String refreshToken) throws IOException {
        Protocol request = new Protocol(Protocol.Action.AUTH_LOGOUT);
        request.put("refreshToken", refreshToken);
        
        return sendRequest(request);
    }
    
    /**
     * Refresh access token
     */
    public Protocol refreshToken(String refreshToken) throws IOException {
        Protocol request = new Protocol(Protocol.Action.AUTH_REFRESH_TOKEN);
        request.put("refreshToken", refreshToken);
        
        return sendRequest(request);
    }
    
    /**
     * Search users
     */
    public Protocol searchUsers(String token, String query) throws IOException {
        Protocol request = new Protocol(Protocol.Action.USER_SEARCH, token);
        request.put("query", query);
        
        return sendRequest(request);
    }
    
    /**
     * Send friend request
     */
    public Protocol sendFriendRequest(String token, String receiverEmail) throws IOException {
        Protocol request = new Protocol(Protocol.Action.FRIEND_REQUEST_SEND, token);
        request.put("receiverEmail", receiverEmail);
        
        return sendRequest(request);
    }
    
    /**
     * Accept friend request
     */
    public Protocol acceptFriendRequest(String token, int requestId) throws IOException {
        Protocol request = new Protocol(Protocol.Action.FRIEND_REQUEST_ACCEPT, token);
        request.put("requestId", requestId);
        
        return sendRequest(request);
    }
    
    /**
     * Reject friend request
     */
    public Protocol rejectFriendRequest(String token, int requestId) throws IOException {
        Protocol request = new Protocol(Protocol.Action.FRIEND_REQUEST_REJECT, token);
        request.put("requestId", requestId);
        
        return sendRequest(request);
    }
    
    /**
     * Get friend list
     */
    public Protocol getFriendList(String token) throws IOException {
        Protocol request = new Protocol(Protocol.Action.FRIEND_LIST, token);
        return sendRequest(request);
    }
    
    /**
     * Get message history
     */
    public Protocol getMessageHistory(String token, int otherUserId, int limit, int offset) throws IOException {
        Protocol request = new Protocol(Protocol.Action.MESSAGE_HISTORY, token);
        request.put("otherUserId", otherUserId);
        request.put("limit", limit);
        request.put("offset", offset);
        
        return sendRequest(request);
    }
    
    /**
     * Initialize media upload
     */
    public Protocol initializeMediaUpload(String token, String fileName, String fileType, 
                                         long fileSize, String mimeType) throws IOException {
        Protocol request = new Protocol(Protocol.Action.MEDIA_UPLOAD_START, token);
        request.put("fileName", fileName);
        request.put("fileType", fileType);
        request.put("fileSize", fileSize);
        request.put("mimeType", mimeType);
        
        return sendRequest(request);
    }
    
    /**
     * Upload media chunk
     */
    public Protocol uploadMediaChunk(String token, int mediaId, String chunkData, int chunkIndex) throws IOException {
        Protocol request = new Protocol(Protocol.Action.MEDIA_UPLOAD_CHUNK, token);
        request.put("mediaId", mediaId);
        request.put("chunkData", chunkData);
        request.put("chunkIndex", chunkIndex);
        
        return sendRequest(request);
    }
    
    /**
     * Complete media upload
     */
    public Protocol completeMediaUpload(String token, int mediaId, String thumbnailData, Integer duration) throws IOException {
        Protocol request = new Protocol(Protocol.Action.MEDIA_UPLOAD_COMPLETE, token);
        request.put("mediaId", mediaId);
        request.put("thumbnailData", thumbnailData);
        request.put("duration", duration);
        
        return sendRequest(request);
    }
    
    /**
     * Download media
     */
    public Protocol downloadMedia(String token, int mediaId) throws IOException {
        Protocol request = new Protocol(Protocol.Action.MEDIA_DOWNLOAD, token);
        request.put("mediaId", mediaId);
        
        return sendRequest(request);
    }
}