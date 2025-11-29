package common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Message model representing a chat message
 */
public class Message implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum MessageType {
        TEXT,
        IMAGE,
        VIDEO,
        DOCUMENT,
        VOICE,
        SYSTEM,
        // Protocol messages
        TYPING_START,
        TYPING_STOP,
        RECEIPT_DELIVERED,
        RECEIPT_READ,
        FRIEND_REQUEST,
        PRESENCE_UPDATE
    }
    
    public enum DeliveryStatus {
        SENDING,
        SENT,
        DELIVERED,
        READ,
        FAILED
    }
    
    private int messageId;
    private int senderId;
    private int receiverId;
    private MessageType type;
    private String content;
    private Integer mediaId;
    private LocalDateTime timestamp;
    private LocalDateTime editedAt;
    private boolean isDeleted;
    private Integer replyToMessageId;
    private DeliveryStatus deliveryStatus;
    private String senderUsername;
    
    // Constructors
    public Message() {
        this.timestamp = LocalDateTime.now();
        this.deliveryStatus = DeliveryStatus.SENDING;
    }
    
    public Message(MessageType type, int senderId, int receiverId, String content) {
        this();
        this.type = type;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.content = content;
    }
    
    public Message(MessageType type, String content) {
        this();
        this.type = type;
        this.content = content;
    }
    
    // Getters and Setters
    public int getMessageId() {
        return messageId;
    }
    
    public void setMessageId(int messageId) {
        this.messageId = messageId;
    }
    
    public int getSenderId() {
        return senderId;
    }
    
    public void setSenderId(int senderId) {
        this.senderId = senderId;
    }
    
    public int getReceiverId() {
        return receiverId;
    }
    
    public void setReceiverId(int receiverId) {
        this.receiverId = receiverId;
    }
    
    public MessageType getType() {
        return type;
    }
    
    public void setType(MessageType type) {
        this.type = type;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public Integer getMediaId() {
        return mediaId;
    }
    
    public void setMediaId(Integer mediaId) {
        this.mediaId = mediaId;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public LocalDateTime getEditedAt() {
        return editedAt;
    }
    
    public void setEditedAt(LocalDateTime editedAt) {
        this.editedAt = editedAt;
    }
    
    public boolean isDeleted() {
        return isDeleted;
    }
    
    public void setDeleted(boolean deleted) {
        isDeleted = deleted;
    }
    
    public Integer getReplyToMessageId() {
        return replyToMessageId;
    }
    
    public void setReplyToMessageId(Integer replyToMessageId) {
        this.replyToMessageId = replyToMessageId;
    }
    
    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }
    
    public void setDeliveryStatus(DeliveryStatus deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }
    
    public String getSenderUsername() {
        return senderUsername;
    }
    
    public void setSenderUsername(String senderUsername) {
        this.senderUsername = senderUsername;
    }
    
    // Helper methods
    public String getFormattedTime() {
        if (timestamp == null) return "";
        return timestamp.format(DateTimeFormatter.ofPattern("HH:mm"));
    }
    
    public String getFormattedDate() {
        if (timestamp == null) return "";
        LocalDateTime now = LocalDateTime.now();
        if (timestamp.toLocalDate().equals(now.toLocalDate())) {
            return "Today";
        } else if (timestamp.toLocalDate().equals(now.toLocalDate().minusDays(1))) {
            return "Yesterday";
        } else {
            return timestamp.format(DateTimeFormatter.ofPattern("MMM dd, yyyy"));
        }
    }
    
    public boolean isMediaMessage() {
        return type == MessageType.IMAGE || 
               type == MessageType.VIDEO || 
               type == MessageType.DOCUMENT || 
               type == MessageType.VOICE;
    }
    
    @Override
    public String toString() {
        return "Message{" +
                "messageId=" + messageId +
                ", senderId=" + senderId +
                ", receiverId=" + receiverId +
                ", type=" + type +
                ", content='" + content + '\'' +
                ", timestamp=" + timestamp +
                ", deliveryStatus=" + deliveryStatus +
                '}';
    }
}