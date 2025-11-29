package server.service;

import common.model.MediaFile;
import server.dao.MediaDAO;

import java.sql.SQLException;
import java.util.List;

/**
 * Media service handling file uploads and downloads
 */
public class MediaService {
    private final MediaDAO mediaDAO;
    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024; // 50MB
    private static final int CHUNK_SIZE = 1024 * 1024; // 1MB chunks
    
    public MediaService() {
        this.mediaDAO = new MediaDAO();
    }
    
    /**
     * Initialize media upload
     */
    public MediaFile initializeUpload(int uploaderId, String fileName, String fileType, 
                                     long fileSize, String mimeType) throws SQLException {
        // Validate file size
        if (fileSize > MAX_FILE_SIZE) {
            throw new SQLException("File size exceeds maximum allowed size of " + 
                                 (MAX_FILE_SIZE / (1024 * 1024)) + "MB");
        }
        
        // Validate file type
        if (!isAllowedFileType(mimeType)) {
            throw new SQLException("File type not allowed: " + mimeType);
        }
        
        // Calculate chunk count
        int chunkCount = (int) Math.ceil((double) fileSize / CHUNK_SIZE);
        
        // Initialize upload
        MediaFile media = mediaDAO.initializeUpload(uploaderId, fileName, fileType, 
                                                   fileSize, mimeType, chunkCount);
        
        if (media != null) {
            System.out.println("✓ Upload initialized: " + fileName + " (" + media.getMediaId() + ")");
        }
        
        return media;
    }
    
    /**
     * Upload file in one go (for small files)
     */
    public MediaFile uploadComplete(MediaFile media) throws SQLException {
        // Validate
        if (media.getFileData() == null || media.getFileData().isEmpty()) {
            throw new SQLException("File data is required");
        }
        
        // Validate file size
        if (media.getFileSize() > MAX_FILE_SIZE) {
            throw new SQLException("File size exceeds maximum allowed size");
        }
        
        // Save media
        MediaFile saved = mediaDAO.saveMedia(media);
        
        if (saved != null) {
            System.out.println("✓ File uploaded: " + saved.getFileName() + " (" + saved.getMediaId() + ")");
        }
        
        return saved;
    }
    
    /**
     * Upload chunk
     */
    public boolean uploadChunk(int mediaId, String chunkData, int chunkIndex) throws SQLException {
        boolean uploaded = mediaDAO.uploadChunk(mediaId, chunkData, chunkIndex);
        
        if (uploaded) {
            System.out.println("✓ Chunk " + chunkIndex + " uploaded for media " + mediaId);
        }
        
        return uploaded;
    }
    
    /**
     * Complete chunked upload
     */
    public boolean completeUpload(int mediaId, String thumbnailData, Integer duration) throws SQLException {
        boolean completed = mediaDAO.completeUpload(mediaId, thumbnailData, duration);
        
        if (completed) {
            System.out.println("✓ Upload completed for media " + mediaId);
        }
        
        return completed;
    }
    
    /**
     * Get media file
     */
    public MediaFile getMedia(int mediaId) throws SQLException {
        return mediaDAO.getMediaById(mediaId);
    }
    
    /**
     * Get media metadata only
     */
    public MediaFile getMediaMetadata(int mediaId) throws SQLException {
        return mediaDAO.getMediaMetadata(mediaId);
    }
    
    /**
     * Get upload progress
     */
    public double getUploadProgress(int mediaId) throws SQLException {
        return mediaDAO.getUploadProgress(mediaId);
    }
    
    /**
     * Delete media file
     */
    public boolean deleteMedia(int mediaId, int userId) throws SQLException {
        boolean deleted = mediaDAO.deleteMedia(mediaId, userId);
        
        if (deleted) {
            System.out.println("✓ Media deleted: " + mediaId);
        }
        
        return deleted;
    }
    
    /**
     * Mark upload as failed
     */
    public boolean markUploadFailed(int mediaId) throws SQLException {
        return mediaDAO.markUploadFailed(mediaId);
    }
    
    /**
     * Get user's uploaded media
     */
    public List<MediaFile> getUserMedia(int userId, int limit) throws SQLException {
        return mediaDAO.getMediaByUploader(userId, limit);
    }
    
    /**
     * Get total storage used by user
     */
    public long getTotalStorageUsed(int userId) throws SQLException {
        return mediaDAO.getTotalStorageUsed(userId);
    }
    
    /**
     * Clean up incomplete uploads
     */
    public int cleanupIncompleteUploads(int hoursOld) throws SQLException {
        return mediaDAO.cleanupIncompleteUploads(hoursOld);
    }
    
    /**
     * Check if file type is allowed
     */
    private boolean isAllowedFileType(String mimeType) {
        if (mimeType == null) return false;
        
        String[] allowedTypes = {
            "image/jpeg", "image/png", "image/gif", "image/webp",
            "video/mp4", "video/webm", "video/quicktime",
            "audio/mpeg", "audio/wav", "audio/ogg", "audio/webm",
            "application/pdf", "application/msword", 
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        };
        
        for (String allowed : allowedTypes) {
            if (mimeType.startsWith(allowed)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Get chunk size
     */
    public static int getChunkSize() {
        return CHUNK_SIZE;
    }
    
    /**
     * Get max file size
     */
    public static long getMaxFileSize() {
        return MAX_FILE_SIZE;
    }
}