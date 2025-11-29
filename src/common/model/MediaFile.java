package common.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * MediaFile model representing uploaded media (images, videos, documents, voice notes)
 */
public class MediaFile implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum UploadStatus {
        UPLOADING,
        COMPLETE,
        FAILED
    }
    
    private int mediaId;
    private int uploaderId;
    private String fileName;
    private String fileType;
    private long fileSize;
    private String mimeType;
    private String fileData; // Base64 encoded
    private String thumbnailData; // Base64 encoded thumbnail
    private Integer duration; // For audio/video in seconds
    private UploadStatus uploadStatus;
    private LocalDateTime createdAt;
    private int chunkCount;
    private int chunksUploaded;
    
    // Constructors
    public MediaFile() {
        this.uploadStatus = UploadStatus.UPLOADING;
        this.createdAt = LocalDateTime.now();
        this.chunkCount = 1;
        this.chunksUploaded = 0;
    }
    
    public MediaFile(String fileName, String fileType, long fileSize, String mimeType) {
        this();
        this.fileName = fileName;
        this.fileType = fileType;
        this.fileSize = fileSize;
        this.mimeType = mimeType;
    }
    
    // Getters and Setters
    public int getMediaId() {
        return mediaId;
    }
    
    public void setMediaId(int mediaId) {
        this.mediaId = mediaId;
    }
    
    public int getUploaderId() {
        return uploaderId;
    }
    
    public void setUploaderId(int uploaderId) {
        this.uploaderId = uploaderId;
    }
    
    public String getFileName() {
        return fileName;
    }
    
    public void setFileName(String fileName) {
        this.fileName = fileName;
    }
    
    public String getFileType() {
        return fileType;
    }
    
    public void setFileType(String fileType) {
        this.fileType = fileType;
    }
    
    public long getFileSize() {
        return fileSize;
    }
    
    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }
    
    public String getMimeType() {
        return mimeType;
    }
    
    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }
    
    public String getFileData() {
        return fileData;
    }
    
    public void setFileData(String fileData) {
        this.fileData = fileData;
    }
    
    public String getThumbnailData() {
        return thumbnailData;
    }
    
    public void setThumbnailData(String thumbnailData) {
        this.thumbnailData = thumbnailData;
    }
    
    public Integer getDuration() {
        return duration;
    }
    
    public void setDuration(Integer duration) {
        this.duration = duration;
    }
    
    public UploadStatus getUploadStatus() {
        return uploadStatus;
    }
    
    public void setUploadStatus(UploadStatus uploadStatus) {
        this.uploadStatus = uploadStatus;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public int getChunkCount() {
        return chunkCount;
    }
    
    public void setChunkCount(int chunkCount) {
        this.chunkCount = chunkCount;
    }
    
    public int getChunksUploaded() {
        return chunksUploaded;
    }
    
    public void setChunksUploaded(int chunksUploaded) {
        this.chunksUploaded = chunksUploaded;
    }
    
    // Helper methods
    public double getUploadProgress() {
        if (chunkCount == 0) return 0.0;
        return (double) chunksUploaded / chunkCount * 100.0;
    }
    
    public String getFormattedSize() {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.1f KB", fileSize / 1024.0);
        } else if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", fileSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.1f GB", fileSize / (1024.0 * 1024.0 * 1024.0));
        }
    }
    
    public String getFormattedDuration() {
        if (duration == null) return "";
        int minutes = duration / 60;
        int seconds = duration % 60;
        return String.format("%d:%02d", minutes, seconds);
    }
    
    public boolean isImage() {
        return mimeType != null && mimeType.startsWith("image/");
    }
    
    public boolean isVideo() {
        return mimeType != null && mimeType.startsWith("video/");
    }
    
    public boolean isAudio() {
        return mimeType != null && mimeType.startsWith("audio/");
    }
    
    public boolean isDocument() {
        return !isImage() && !isVideo() && !isAudio();
    }
    
    @Override
    public String toString() {
        return "MediaFile{" +
                "mediaId=" + mediaId +
                ", fileName='" + fileName + '\'' +
                ", fileType='" + fileType + '\'' +
                ", fileSize=" + getFormattedSize() +
                ", uploadStatus=" + uploadStatus +
                ", progress=" + String.format("%.1f%%", getUploadProgress()) +
                '}';
    }
}