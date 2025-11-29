package common.protocol;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Protocol wrapper for all client-server communications
 * Provides structured message passing with type safety
 */
public class Protocol implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum Action {
        // Authentication
        AUTH_REGISTER,
        AUTH_LOGIN,
        AUTH_LOGOUT,
        AUTH_REFRESH_TOKEN,
        
        // User management
        USER_UPDATE_PROFILE,
        USER_UPDATE_STATUS,
        USER_SEARCH,
        
        // Friend management
        FRIEND_REQUEST_SEND,
        FRIEND_REQUEST_ACCEPT,
        FRIEND_REQUEST_REJECT,
        FRIEND_REQUEST_CANCEL,
        FRIEND_LIST,
        FRIEND_SEARCH,
        
        // Messaging
        MESSAGE_SEND,
        MESSAGE_HISTORY,
        MESSAGE_DELIVERED,
        MESSAGE_READ,
        MESSAGE_DELETE,
        MESSAGE_EDIT,
        
        // Media
        MEDIA_UPLOAD_START,
        MEDIA_UPLOAD_CHUNK,
        MEDIA_UPLOAD_COMPLETE,
        MEDIA_DOWNLOAD,
        
        // Real-time events
        TYPING_START,
        TYPING_STOP,
        PRESENCE_ONLINE,
        PRESENCE_OFFLINE,
        
        // Responses
        SUCCESS,
        ERROR,
        
        // System
        PING,
        PONG
    }
    
    private Action action;
    private String token; // JWT token for authenticated requests
    private Map<String, Object> data;
    private boolean success;
    private String errorMessage;
    private long timestamp;
    
    // Constructors
    public Protocol() {
        this.data = new HashMap<>();
        this.timestamp = System.currentTimeMillis();
        this.success = true;
    }
    
    public Protocol(Action action) {
        this();
        this.action = action;
    }
    
    public Protocol(Action action, String token) {
        this(action);
        this.token = token;
    }
    
    // Static factory methods
    public static Protocol success(Action action) {
        Protocol p = new Protocol(action);
        p.setSuccess(true);
        return p;
    }
    
    public static Protocol error(Action action, String errorMessage) {
        Protocol p = new Protocol(action);
        p.setSuccess(false);
        p.setErrorMessage(errorMessage);
        return p;
    }
    
    // Getters and Setters
    public Action getAction() {
        return action;
    }
    
    public void setAction(Action action) {
        this.action = action;
    }
    
    public String getToken() {
        return token;
    }
    
    public void setToken(String token) {
        this.token = token;
    }
    
    public Map<String, Object> getData() {
        return data;
    }
    
    public void setData(Map<String, Object> data) {
        this.data = data;
    }
    
    public boolean isSuccess() {
        return success;
    }
    
    public void setSuccess(boolean success) {
        this.success = success;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
    
    // Helper methods
    public Protocol put(String key, Object value) {
        data.put(key, value);
        return this;
    }
    
    public Object get(String key) {
        return data.get(key);
    }
    
    public String getString(String key) {
        Object value = data.get(key);
        return value != null ? value.toString() : null;
    }
    
    public Integer getInt(String key) {
        Object value = data.get(key);
        if (value instanceof Integer) {
            return (Integer) value;
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
    
    public Long getLong(String key) {
        Object value = data.get(key);
        if (value instanceof Long) {
            return (Long) value;
        } else if (value instanceof Integer) {
            return ((Integer) value).longValue();
        } else if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
    
    public Boolean getBoolean(String key) {
        Object value = data.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        } else if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        return null;
    }
    
    public boolean has(String key) {
        return data.containsKey(key);
    }
    
    @Override
    public String toString() {
        return "Protocol{" +
                "action=" + action +
                ", success=" + success +
                ", data=" + data.keySet() +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}