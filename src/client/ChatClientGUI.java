package client;

import client.service.ClientService;
import client.ui.LoginPanel;
import client.ui.MainChatPanel;
import common.model.User;

import javax.swing.*;
import java.awt.*;

/**
 * Main GUI application for the chat client
 */
public class ChatClientGUI extends JFrame {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 5555;
    private static final int WEBSOCKET_PORT = 5556;
    
    private ClientService clientService;
    private CardLayout cardLayout;
    private JPanel mainPanel;
    
    private LoginPanel loginPanel;
    private MainChatPanel chatPanel;
    
    public ChatClientGUI() {
        setTitle("WhatsApp Clone - Chat Application");
        setSize(1200, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        
        // Initialize client service
        clientService = new ClientService(SERVER_HOST, SERVER_PORT, WEBSOCKET_PORT);
        setupServiceListeners();
        
        // Set look and feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        // Setup UI
        setupUI();
        
        // Handle window closing
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                clientService.logout();
            }
        });
    }
    
    private void setupUI() {
        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);
        
        // Create panels
        loginPanel = new LoginPanel(this);
        chatPanel = new MainChatPanel(this);
        
        // Add panels to card layout
        mainPanel.add(loginPanel, "LOGIN");
        mainPanel.add(chatPanel, "CHAT");
        
        add(mainPanel);
        
        // Show login panel initially
        cardLayout.show(mainPanel, "LOGIN");
    }
    
    private void setupServiceListeners() {
        clientService.setAuthListener(new ClientService.AuthListener() {
            @Override
            public void onLoginSuccess(User user) {
                SwingUtilities.invokeLater(() -> {
                    System.out.println("✓ Login successful: " + user.getUsername());
                    chatPanel.initialize(user);
                    cardLayout.show(mainPanel, "CHAT");
                });
            }
            
            @Override
            public void onLoginFailed(String error) {
                SwingUtilities.invokeLater(() -> {
                    loginPanel.showError(error);
                });
            }
            
            @Override
            public void onLogout() {
                SwingUtilities.invokeLater(() -> {
                    cardLayout.show(mainPanel, "LOGIN");
                    loginPanel.clearFields();
                });
            }
        });
        
        clientService.setMessageListener(new ClientService.MessageListener() {
            @Override
            public void onMessageReceived(common.model.Message message) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.handleIncomingMessage(message);
                });
            }
            
            @Override
            public void onMessageSent(common.model.Message message) {
                // Handle sent confirmation if needed
            }
            
            @Override
            public void onTypingStarted(int userId) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.showTypingIndicator(userId);
                });
            }
            
            @Override
            public void onTypingStopped(int userId) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.hideTypingIndicator(userId);
                });
            }
        });
        
        clientService.setFriendListener(new ClientService.FriendListener() {
            @Override
            public void onFriendsUpdated(java.util.List<User> friends) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.updateFriendList(friends);
                });
            }
            
            @Override
            public void onFriendRequestReceived(common.model.FriendRequest request) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.showFriendRequest(request);
                });
            }
            
            @Override
            public void onPresenceUpdate(int userId, boolean isOnline) {
                SwingUtilities.invokeLater(() -> {
                    chatPanel.updateFriendPresence(userId, isOnline);
                });
            }
        });
    }
    
    // Public methods for panels to access
    
    public void performLogin(String email, String password) {
        new Thread(() -> {
            clientService.login(email, password);
        }).start();
    }
    
    public void performRegister(String email, String username, String password) {
        new Thread(() -> {
            boolean success = clientService.register(email, username, password);
            if (!success) {
                SwingUtilities.invokeLater(() -> {
                    loginPanel.showError("Registration failed");
                });
            }
        }).start();
    }
    
    public void performLogout() {
        clientService.logout();
    }
    
    public ClientService getClientService() {
        return clientService;
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ChatClientGUI gui = new ChatClientGUI();
            gui.setVisible(true);
        });
    }
}