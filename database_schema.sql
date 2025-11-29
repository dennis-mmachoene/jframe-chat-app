-- ============================================================================
-- PostgreSQL Database Schema for WhatsApp-like Chat Application
-- ============================================================================
-- Run this script to create the complete database schema
-- Usage: psql -U postgres -d chatapp -f database_schema.sql

-- Drop existing tables (for clean reinstall)
DROP TABLE IF EXISTS message_receipts CASCADE;
DROP TABLE IF EXISTS messages CASCADE;
DROP TABLE IF EXISTS media_files CASCADE;
DROP TABLE IF EXISTS friend_requests CASCADE;
DROP TABLE IF EXISTS friendships CASCADE;
DROP TABLE IF EXISTS user_sessions CASCADE;
DROP TABLE IF EXISTS refresh_tokens CASCADE;
DROP TABLE IF EXISTS users CASCADE;

-- ============================================================================
-- USERS TABLE
-- ============================================================================
CREATE TABLE users (
    user_id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    username VARCHAR(100) NOT NULL,
    profile_picture TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_seen TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_online BOOLEAN DEFAULT FALSE,
    status_message VARCHAR(500),
    CONSTRAINT email_format CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$')
);

CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_online ON users(is_online, last_seen);

-- ============================================================================
-- REFRESH TOKENS TABLE (for JWT authentication)
-- ============================================================================
CREATE TABLE refresh_tokens (
    token_id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    token VARCHAR(500) UNIQUE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    is_revoked BOOLEAN DEFAULT FALSE,
    device_info VARCHAR(255)
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);
CREATE INDEX idx_refresh_tokens_expiry ON refresh_tokens(expires_at, is_revoked);

-- ============================================================================
-- USER SESSIONS TABLE (track active connections)
-- ============================================================================
CREATE TABLE user_sessions (
    session_id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    session_token VARCHAR(255) UNIQUE NOT NULL,
    ip_address VARCHAR(45),
    user_agent VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_activity TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE
);

CREATE INDEX idx_sessions_user ON user_sessions(user_id, is_active);
CREATE INDEX idx_sessions_token ON user_sessions(session_token);

-- ============================================================================
-- FRIENDSHIPS TABLE
-- ============================================================================
CREATE TABLE friendships (
    friendship_id SERIAL PRIMARY KEY,
    user_id1 INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    user_id2 INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT different_users CHECK (user_id1 != user_id2),
    CONSTRAINT ordered_users CHECK (user_id1 < user_id2),
    CONSTRAINT unique_friendship UNIQUE (user_id1, user_id2)
);

CREATE INDEX idx_friendships_user1 ON friendships(user_id1);
CREATE INDEX idx_friendships_user2 ON friendships(user_id2);

-- ============================================================================
-- FRIEND REQUESTS TABLE
-- ============================================================================
CREATE TABLE friend_requests (
    request_id SERIAL PRIMARY KEY,
    sender_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    receiver_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    status VARCHAR(20) DEFAULT 'pending' CHECK (status IN ('pending', 'accepted', 'rejected', 'cancelled')),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT different_request_users CHECK (sender_id != receiver_id),
    CONSTRAINT unique_request UNIQUE (sender_id, receiver_id)
);

CREATE INDEX idx_friend_requests_receiver ON friend_requests(receiver_id, status);
CREATE INDEX idx_friend_requests_sender ON friend_requests(sender_id, status);

-- ============================================================================
-- MESSAGES TABLE
-- ============================================================================
CREATE TABLE messages (
    message_id SERIAL PRIMARY KEY,
    sender_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    receiver_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    message_type VARCHAR(20) DEFAULT 'text' CHECK (message_type IN ('text', 'image', 'video', 'document', 'voice', 'system')),
    content TEXT,
    media_id INTEGER,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    edited_at TIMESTAMP,
    is_deleted BOOLEAN DEFAULT FALSE,
    reply_to_message_id INTEGER REFERENCES messages(message_id) ON DELETE SET NULL
);

CREATE INDEX idx_messages_sender ON messages(sender_id, created_at DESC);
CREATE INDEX idx_messages_receiver ON messages(receiver_id, created_at DESC);
CREATE INDEX idx_messages_conversation ON messages(sender_id, receiver_id, created_at DESC);
CREATE INDEX idx_messages_media ON messages(media_id);

-- ============================================================================
-- MEDIA FILES TABLE
-- ============================================================================
CREATE TABLE media_files (
    media_id SERIAL PRIMARY KEY,
    uploader_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    file_size BIGINT NOT NULL,
    mime_type VARCHAR(100),
    file_data TEXT NOT NULL, -- Base64 encoded
    thumbnail_data TEXT,
    duration INTEGER, -- for audio/video in seconds
    upload_status VARCHAR(20) DEFAULT 'complete' CHECK (upload_status IN ('uploading', 'complete', 'failed')),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    chunk_count INTEGER DEFAULT 1,
    chunks_uploaded INTEGER DEFAULT 1
);

CREATE INDEX idx_media_uploader ON media_files(uploader_id, created_at DESC);
CREATE INDEX idx_media_upload_status ON media_files(upload_status);

-- ============================================================================
-- MESSAGE RECEIPTS TABLE (delivery & read status)
-- ============================================================================
CREATE TABLE message_receipts (
    receipt_id SERIAL PRIMARY KEY,
    message_id INTEGER NOT NULL REFERENCES messages(message_id) ON DELETE CASCADE,
    user_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('sent', 'delivered', 'read')),
    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT unique_receipt UNIQUE (message_id, user_id, status)
);

CREATE INDEX idx_receipts_message ON message_receipts(message_id, status);
CREATE INDEX idx_receipts_user ON message_receipts(user_id, timestamp DESC);

-- ============================================================================
-- STORED PROCEDURES & FUNCTIONS
-- ============================================================================

-- Function to get conversation between two users
CREATE OR REPLACE FUNCTION get_conversation(
    p_user1_id INTEGER,
    p_user2_id INTEGER,
    p_limit INTEGER DEFAULT 50,
    p_offset INTEGER DEFAULT 0
)
RETURNS TABLE (
    message_id INTEGER,
    sender_id INTEGER,
    receiver_id INTEGER,
    message_type VARCHAR,
    content TEXT,
    media_id INTEGER,
    created_at TIMESTAMP,
    sender_username VARCHAR,
    delivery_status VARCHAR
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        m.message_id,
        m.sender_id,
        m.receiver_id,
        m.message_type,
        m.content,
        m.media_id,
        m.created_at,
        u.username AS sender_username,
        COALESCE(
            (SELECT mr.status 
             FROM message_receipts mr 
             WHERE mr.message_id = m.message_id 
             ORDER BY 
                CASE mr.status 
                    WHEN 'read' THEN 3
                    WHEN 'delivered' THEN 2
                    WHEN 'sent' THEN 1
                END DESC
             LIMIT 1),
            'sent'
        ) AS delivery_status
    FROM messages m
    JOIN users u ON m.sender_id = u.user_id
    WHERE 
        (m.sender_id = p_user1_id AND m.receiver_id = p_user2_id)
        OR (m.sender_id = p_user2_id AND m.receiver_id = p_user1_id)
        AND m.is_deleted = FALSE
    ORDER BY m.created_at DESC
    LIMIT p_limit OFFSET p_offset;
END;
$$ LANGUAGE plpgsql;

-- Function to update user online status
CREATE OR REPLACE FUNCTION update_user_presence(
    p_user_id INTEGER,
    p_is_online BOOLEAN
)
RETURNS VOID AS $$
BEGIN
    UPDATE users 
    SET 
        is_online = p_is_online,
        last_seen = CURRENT_TIMESTAMP
    WHERE user_id = p_user_id;
END;
$$ LANGUAGE plpgsql;

-- Function to get user's friends with presence info
CREATE OR REPLACE FUNCTION get_friends_with_presence(p_user_id INTEGER)
RETURNS TABLE (
    friend_id INTEGER,
    username VARCHAR,
    email VARCHAR,
    profile_picture TEXT,
    is_online BOOLEAN,
    last_seen TIMESTAMP,
    status_message VARCHAR,
    unread_count BIGINT
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        u.user_id AS friend_id,
        u.username,
        u.email,
        u.profile_picture,
        u.is_online,
        u.last_seen,
        u.status_message,
        (SELECT COUNT(*) 
         FROM messages m
         LEFT JOIN message_receipts mr ON m.message_id = mr.message_id 
            AND mr.user_id = p_user_id 
            AND mr.status = 'read'
         WHERE m.sender_id = u.user_id 
            AND m.receiver_id = p_user_id
            AND mr.receipt_id IS NULL
            AND m.is_deleted = FALSE
        ) AS unread_count
    FROM users u
    WHERE u.user_id IN (
        SELECT user_id2 FROM friendships WHERE user_id1 = p_user_id
        UNION
        SELECT user_id1 FROM friendships WHERE user_id2 = p_user_id
    )
    ORDER BY u.is_online DESC, u.last_seen DESC;
END;
$$ LANGUAGE plpgsql;

-- Trigger to auto-accept friendship when request is accepted
CREATE OR REPLACE FUNCTION create_friendship_on_accept()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.status = 'accepted' AND OLD.status = 'pending' THEN
        INSERT INTO friendships (user_id1, user_id2)
        VALUES (
            LEAST(NEW.sender_id, NEW.receiver_id),
            GREATEST(NEW.sender_id, NEW.receiver_id)
        )
        ON CONFLICT (user_id1, user_id2) DO NOTHING;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_create_friendship
AFTER UPDATE ON friend_requests
FOR EACH ROW
EXECUTE FUNCTION create_friendship_on_accept();

-- ============================================================================
-- SEED DATA (Optional - for testing)
-- ============================================================================

-- Insert test users (passwords are 'password123' hashed with bcrypt)
-- Note: In production, use proper password hashing from your Java application
INSERT INTO users (email, username, password_hash, status_message) VALUES
('alice@example.com', 'Alice Johnson', '$2a$10$7Z8wZ9Zu9Zu9Zu9Zu9Zu9uK9K9K9K9K9K9K9K9K9K9K9K9K9K9K9K', 'Hey there! Using WhatsApp Clone'),
('bob@example.com', 'Bob Smith', '$2a$10$7Z8wZ9Zu9Zu9Zu9Zu9Zu9uK9K9K9K9K9K9K9K9K9K9K9K9K9K9K9K', 'Available'),
('charlie@example.com', 'Charlie Brown', '$2a$10$7Z8wZ9Zu9Zu9Zu9Zu9Zu9uK9K9K9K9K9K9K9K9K9K9K9K9K9K9K9K', 'Busy');

-- ============================================================================
-- PERFORMANCE VIEWS
-- ============================================================================

-- View for recent conversations
CREATE OR REPLACE VIEW recent_conversations AS
SELECT DISTINCT ON (conversation_pair)
    CASE 
        WHEN sender_id < receiver_id THEN sender_id 
        ELSE receiver_id 
    END AS user_id,
    CASE 
        WHEN sender_id < receiver_id THEN receiver_id 
        ELSE sender_id 
    END AS other_user_id,
    CONCAT(
        LEAST(sender_id, receiver_id), 
        '-', 
        GREATEST(sender_id, receiver_id)
    ) AS conversation_pair,
    message_id,
    sender_id,
    message_type,
    content,
    created_at,
    (SELECT username FROM users WHERE user_id = 
        CASE WHEN sender_id < receiver_id THEN receiver_id ELSE sender_id END
    ) AS other_username
FROM messages
WHERE is_deleted = FALSE
ORDER BY conversation_pair, created_at DESC;

-- ============================================================================
-- MAINTENANCE & CLEANUP
-- ============================================================================

-- Function to clean up expired tokens (run periodically)
CREATE OR REPLACE FUNCTION cleanup_expired_tokens()
RETURNS INTEGER AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    DELETE FROM refresh_tokens
    WHERE expires_at < CURRENT_TIMESTAMP
    OR is_revoked = TRUE;
    
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;

-- Function to cleanup inactive sessions (older than 30 days)
CREATE OR REPLACE FUNCTION cleanup_inactive_sessions()
RETURNS INTEGER AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    DELETE FROM user_sessions
    WHERE last_activity < CURRENT_TIMESTAMP - INTERVAL '30 days'
    OR (is_active = FALSE AND created_at < CURRENT_TIMESTAMP - INTERVAL '7 days');
    
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- GRANT PERMISSIONS (adjust username as needed)
-- ============================================================================
-- GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO chatapp_user;
-- GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO chatapp_user;

-- ============================================================================
-- VERIFICATION QUERIES
-- ============================================================================
-- Run these to verify the schema was created correctly:
-- SELECT table_name FROM information_schema.tables WHERE table_schema = 'public';
-- SELECT * FROM users;
-- SELECT * FROM friendships;

COMMENT ON TABLE users IS 'Core user account information with authentication credentials';
COMMENT ON TABLE messages IS 'All chat messages between users';
COMMENT ON TABLE message_receipts IS 'Tracking delivery and read status for messages';
COMMENT ON TABLE media_files IS 'Storage for images, videos, documents, and voice notes';
COMMENT ON TABLE friendships IS 'Established friend connections between users';
COMMENT ON TABLE friend_requests IS 'Pending, accepted, or rejected friend requests';
COMMENT ON TABLE refresh_tokens IS 'JWT refresh tokens for session management';
COMMENT ON TABLE user_sessions IS 'Active user sessions and connection tracking';