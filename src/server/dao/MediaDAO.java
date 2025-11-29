package server.dao;

import common.model.MediaFile;
import common.model.MediaFile.UploadStatus;
import server.config.DatabaseConfig;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for MediaFile operations
 */
public class MediaDAO {
    private final DatabaseConfig dbConfig;
    
    public MediaDAO() {
        this.dbConfig = DatabaseConfig.getInstance();
    }
    
    /**
     * Initialize media upload (create record for chunked upload)
     */
    public MediaFile initializeUpload(int uploaderId, String fileName, String fileType, 
                                     long fileSize, String mimeType, int chunkCount) throws SQLException {
        String sql = "INSERT INTO media_files (uploader_id, file_name, file_type, file_size, " +
                    "mime_type, file_data, upload_status, chunk_count, chunks_uploaded) " +
                    "VALUES (?, ?, ?, ?, ?, '', 'uploading', ?, 0) " +
                    "RETURNING media_id, created_at";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, uploaderId);
            stmt.setString(2, fileName);
            stmt.setString(3, fileType);
            stmt.setLong(4, fileSize);
            stmt.setString(5, mimeType);
            stmt.setInt(6, chunkCount);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    MediaFile media = new MediaFile(fileName, fileType, fileSize, mimeType);
                    media.setMediaId(rs.getInt("media_id"));
                    media.setUploaderId(uploaderId);
                    media.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    media.setUploadStatus(UploadStatus.UPLOADING);
                    media.setChunkCount(chunkCount);
                    media.setChunksUploaded(0);
                    return media;
                }
            }
        }
        return null;
    }
    
    /**
     * Save complete media file (for small files uploaded in one go)
     */
    public MediaFile saveMedia(MediaFile media) throws SQLException {
        String sql = "INSERT INTO media_files (uploader_id, file_name, file_type, file_size, " +
                    "mime_type, file_data, thumbnail_data, duration, upload_status) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'complete') " +
                    "RETURNING media_id, created_at";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, media.getUploaderId());
            stmt.setString(2, media.getFileName());
            stmt.setString(3, media.getFileType());
            stmt.setLong(4, media.getFileSize());
            stmt.setString(5, media.getMimeType());
            stmt.setString(6, media.getFileData());
            stmt.setString(7, media.getThumbnailData());
            
            if (media.getDuration() != null) {
                stmt.setInt(8, media.getDuration());
            } else {
                stmt.setNull(8, Types.INTEGER);
            }
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    media.setMediaId(rs.getInt("media_id"));
                    media.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    media.setUploadStatus(UploadStatus.COMPLETE);
                    return media;
                }
            }
        }
        return null;
    }
    
    /**
     * Append chunk to media file data
     */
    public boolean uploadChunk(int mediaId, String chunkData, int chunkIndex) throws SQLException {
        // For simplicity, we concatenate chunks to file_data
        // In production, consider using PostgreSQL BYTEA or external storage
        String sql = "UPDATE media_files SET " +
                    "file_data = file_data || ?, " +
                    "chunks_uploaded = chunks_uploaded + 1 " +
                    "WHERE media_id = ? AND upload_status = 'uploading'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, chunkData);
            stmt.setInt(2, mediaId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Complete chunked upload
     */
    public boolean completeUpload(int mediaId, String thumbnailData, Integer duration) throws SQLException {
        String sql = "UPDATE media_files SET " +
                    "upload_status = 'complete', " +
                    "thumbnail_data = ?, " +
                    "duration = ? " +
                    "WHERE media_id = ? AND upload_status = 'uploading' " +
                    "AND chunks_uploaded = chunk_count";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, thumbnailData);
            
            if (duration != null) {
                stmt.setInt(2, duration);
            } else {
                stmt.setNull(2, Types.INTEGER);
            }
            
            stmt.setInt(3, mediaId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Get media file by ID
     */
    public MediaFile getMediaById(int mediaId) throws SQLException {
        String sql = "SELECT * FROM media_files WHERE media_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, mediaId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToMedia(rs);
                }
            }
        }
        return null;
    }
    
    /**
     * Get media file without data (metadata only)
     */
    public MediaFile getMediaMetadata(int mediaId) throws SQLException {
        String sql = "SELECT media_id, uploader_id, file_name, file_type, file_size, " +
                    "mime_type, duration, upload_status, created_at, chunk_count, chunks_uploaded " +
                    "FROM media_files WHERE media_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, mediaId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    MediaFile media = new MediaFile();
                    media.setMediaId(rs.getInt("media_id"));
                    media.setUploaderId(rs.getInt("uploader_id"));
                    media.setFileName(rs.getString("file_name"));
                    media.setFileType(rs.getString("file_type"));
                    media.setFileSize(rs.getLong("file_size"));
                    media.setMimeType(rs.getString("mime_type"));
                    
                    Integer duration = (Integer) rs.getObject("duration");
                    media.setDuration(duration);
                    
                    media.setUploadStatus(UploadStatus.valueOf(
                        rs.getString("upload_status").toUpperCase()));
                    media.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    media.setChunkCount(rs.getInt("chunk_count"));
                    media.setChunksUploaded(rs.getInt("chunks_uploaded"));
                    
                    return media;
                }
            }
        }
        return null;
    }
    
    /**
     * Get media files uploaded by user
     */
    public List<MediaFile> getMediaByUploader(int uploaderId, int limit) throws SQLException {
        String sql = "SELECT media_id, uploader_id, file_name, file_type, file_size, " +
                    "mime_type, duration, upload_status, created_at " +
                    "FROM media_files WHERE uploader_id = ? " +
                    "ORDER BY created_at DESC LIMIT ?";
        
        List<MediaFile> mediaList = new ArrayList<>();
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, uploaderId);
            stmt.setInt(2, limit);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    MediaFile media = new MediaFile();
                    media.setMediaId(rs.getInt("media_id"));
                    media.setUploaderId(rs.getInt("uploader_id"));
                    media.setFileName(rs.getString("file_name"));
                    media.setFileType(rs.getString("file_type"));
                    media.setFileSize(rs.getLong("file_size"));
                    media.setMimeType(rs.getString("mime_type"));
                    
                    Integer duration = (Integer) rs.getObject("duration");
                    media.setDuration(duration);
                    
                    media.setUploadStatus(UploadStatus.valueOf(
                        rs.getString("upload_status").toUpperCase()));
                    media.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                    
                    mediaList.add(media);
                }
            }
        }
        return mediaList;
    }
    
    /**
     * Delete media file
     */
    public boolean deleteMedia(int mediaId, int uploaderId) throws SQLException {
        String sql = "DELETE FROM media_files WHERE media_id = ? AND uploader_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, mediaId);
            stmt.setInt(2, uploaderId);
            
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Mark upload as failed
     */
    public boolean markUploadFailed(int mediaId) throws SQLException {
        String sql = "UPDATE media_files SET upload_status = 'failed' WHERE media_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, mediaId);
            return stmt.executeUpdate() > 0;
        }
    }
    
    /**
     * Get upload progress
     */
    public double getUploadProgress(int mediaId) throws SQLException {
        String sql = "SELECT chunk_count, chunks_uploaded FROM media_files WHERE media_id = ?";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, mediaId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int total = rs.getInt("chunk_count");
                    int uploaded = rs.getInt("chunks_uploaded");
                    if (total == 0) return 0.0;
                    return (double) uploaded / total * 100.0;
                }
            }
        }
        return 0.0;
    }
    
    /**
     * Clean up incomplete uploads older than specified hours
     */
    public int cleanupIncompleteUploads(int hoursOld) throws SQLException {
        String sql = "DELETE FROM media_files WHERE upload_status = 'uploading' " +
                    "AND created_at < CURRENT_TIMESTAMP - INTERVAL '? hours'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, hoursOld);
            return stmt.executeUpdate();
        }
    }
    
    /**
     * Get total storage used by user
     */
    public long getTotalStorageUsed(int uploaderId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(file_size), 0) FROM media_files " +
                    "WHERE uploader_id = ? AND upload_status = 'complete'";
        
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, uploaderId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return 0L;
    }
    
    /**
     * Map ResultSet to MediaFile object
     */
    private MediaFile mapResultSetToMedia(ResultSet rs) throws SQLException {
        MediaFile media = new MediaFile();
        media.setMediaId(rs.getInt("media_id"));
        media.setUploaderId(rs.getInt("uploader_id"));
        media.setFileName(rs.getString("file_name"));
        media.setFileType(rs.getString("file_type"));
        media.setFileSize(rs.getLong("file_size"));
        media.setMimeType(rs.getString("mime_type"));
        media.setFileData(rs.getString("file_data"));
        media.setThumbnailData(rs.getString("thumbnail_data"));
        
        Integer duration = (Integer) rs.getObject("duration");
        media.setDuration(duration);
        
        media.setUploadStatus(UploadStatus.valueOf(
            rs.getString("upload_status").toUpperCase()));
        media.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        media.setChunkCount(rs.getInt("chunk_count"));
        media.setChunksUploaded(rs.getInt("chunks_uploaded"));
        
        return media;
    }
}