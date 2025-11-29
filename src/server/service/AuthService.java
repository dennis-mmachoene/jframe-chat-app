package server.service;

import common.dto.AuthResponse;
import common.model.User;
import server.dao.UserDAO;
import server.security.JWTUtil;
import server.security.PasswordUtil;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * Authentication service handling user registration, login, and token management
 */
public class AuthService {
    private final UserDAO userDAO;
    private final RefreshTokenService tokenService;
    
    public AuthService() {
        this.userDAO = new UserDAO();
        this.tokenService = new RefreshTokenService();
    }
    
    /**
     * Register a new user
     */
    public AuthResponse register(String email, String username, String password) {
        try {
            // Validate input
            if (email == null || email.trim().isEmpty()) {
                return AuthResponse.error("Email is required");
            }
            if (username == null || username.trim().isEmpty()) {
                return AuthResponse.error("Username is required");
            }
            if (password == null || password.isEmpty()) {
                return AuthResponse.error("Password is required");
            }
            
            // Validate email format
            if (!isValidEmail(email)) {
                return AuthResponse.error("Invalid email format");
            }
            
            // Validate password strength
            if (!PasswordUtil.isPasswordStrong(password)) {
                return AuthResponse.error(PasswordUtil.getPasswordStrengthMessage(password));
            }
            
            // Check if email already exists
            if (userDAO.emailExists(email)) {
                return AuthResponse.error("Email already registered");
            }
            
            // Hash password
            String passwordHash = PasswordUtil.hashPassword(password);
            
            // Create user
            User user = userDAO.createUser(email, username, passwordHash);
            if (user == null) {
                return AuthResponse.error("Failed to create user account");
            }
            
            // Generate tokens
            String accessToken = JWTUtil.generateAccessToken(user.getUserId(), user.getEmail(), user.getUsername());
            String refreshToken = JWTUtil.generateRefreshToken(user.getUserId());
            
            // Store refresh token
            tokenService.storeRefreshToken(user.getUserId(), refreshToken, null);
            
            System.out.println("✓ User registered: " + user.getEmail());
            
            return AuthResponse.success(user, accessToken, refreshToken, JWTUtil.getAccessTokenValidity());
            
        } catch (SQLException e) {
            System.err.println("Registration error: " + e.getMessage());
            return AuthResponse.error("Registration failed: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error during registration: " + e.getMessage());
            return AuthResponse.error("Registration failed due to server error");
        }
    }
    
    /**
     * Login user
     */
    public AuthResponse login(String email, String password) {
        try {
            // Validate input
            if (email == null || email.trim().isEmpty()) {
                return AuthResponse.error("Email is required");
            }
            if (password == null || password.isEmpty()) {
                return AuthResponse.error("Password is required");
            }
            
            // Get user
            User user = userDAO.findByEmail(email);
            if (user == null) {
                return AuthResponse.error("Invalid email or password");
            }
            
            // Verify password
            String passwordHash = userDAO.getPasswordHash(email);
            if (!PasswordUtil.verifyPassword(password, passwordHash)) {
                return AuthResponse.error("Invalid email or password");
            }
            
            // Generate tokens
            String accessToken = JWTUtil.generateAccessToken(user.getUserId(), user.getEmail(), user.getUsername());
            String refreshToken = JWTUtil.generateRefreshToken(user.getUserId());
            
            // Store refresh token
            tokenService.storeRefreshToken(user.getUserId(), refreshToken, null);
            
            // Update last seen
            userDAO.updateLastSeen(user.getUserId());
            
            System.out.println("✓ User logged in: " + user.getEmail());
            
            return AuthResponse.success(user, accessToken, refreshToken, JWTUtil.getAccessTokenValidity());
            
        } catch (SQLException e) {
            System.err.println("Login error: " + e.getMessage());
            return AuthResponse.error("Login failed: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error during login: " + e.getMessage());
            return AuthResponse.error("Login failed due to server error");
        }
    }
    
    /**
     * Refresh access token using refresh token
     */
    public AuthResponse refreshToken(String refreshToken) {
        try {
            // Validate refresh token
            if (refreshToken == null || refreshToken.isEmpty()) {
                return AuthResponse.error("Refresh token is required");
            }
            
            // Check if token is valid and not revoked
            if (!tokenService.isTokenValid(refreshToken)) {
                return AuthResponse.error("Invalid or expired refresh token");
            }
            
            // Extract user ID from token
            Integer userId = JWTUtil.getUserIdFromToken(refreshToken);
            if (userId == null) {
                return AuthResponse.error("Invalid token");
            }
            
            // Get user
            User user = userDAO.findById(userId);
            if (user == null) {
                return AuthResponse.error("User not found");
            }
            
            // Generate new access token
            String newAccessToken = JWTUtil.generateAccessToken(user.getUserId(), user.getEmail(), user.getUsername());
            
            System.out.println("✓ Token refreshed for user: " + user.getEmail());
            
            AuthResponse response = AuthResponse.success(user, newAccessToken, refreshToken, JWTUtil.getAccessTokenValidity());
            return response;
            
        } catch (Exception e) {
            System.err.println("Token refresh error: " + e.getMessage());
            return AuthResponse.error("Failed to refresh token");
        }
    }
    
    /**
     * Logout user (revoke refresh token)
     */
    public boolean logout(String refreshToken) {
        try {
            if (refreshToken == null || refreshToken.isEmpty()) {
                return false;
            }
            
            return tokenService.revokeToken(refreshToken);
            
        } catch (Exception e) {
            System.err.println("Logout error: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Validate access token
     */
    public Integer validateAccessToken(String accessToken) {
        try {
            if (accessToken == null || accessToken.isEmpty()) {
                return null;
            }
            
            if (!JWTUtil.isAccessToken(accessToken)) {
                return null;
            }
            
            return JWTUtil.getUserIdFromToken(accessToken);
            
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Validate email format
     */
    private boolean isValidEmail(String email) {
        if (email == null) return false;
        String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
        return email.matches(emailRegex);
    }
}