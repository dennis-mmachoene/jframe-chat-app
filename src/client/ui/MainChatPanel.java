package client.ui;

import client.ChatClientGUI;
import client.service.ClientService;
import common.model.FriendRequest;
import common.model.Message;
import common.model.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main chat interface panel
 */
public class MainChatPanel extends JPanel {
    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color SECONDARY = new Color(241, 245, 249);
    private static final Color BACKGROUND = new Color(248, 250, 252);
    private static final Color TEXT_DARK = new Color(15, 23, 42);
    private static final Color TEXT_LIGHT = new Color(100, 116, 139);
    
    private final ChatClientGUI parent;
    private User currentUser;
    private User selectedFriend;
    
    // UI Components
    private JLabel userInfoLabel;
    private DefaultListModel<User> friendListModel;
    private JList<User> friendList;
    private JTextPane chatArea;
    private JTextField messageField;
    private JButton sendButton;
    private JLabel statusLabel;
    private JLabel typingLabel;
    
    // Message storage
    private Map<Integer, java.util.List<Message>> conversationCache;
    
    public MainChatPanel(ChatClientGUI parent) {
        this.parent = parent;
        this.conversationCache = new HashMap<>();
        setLayout(new BorderLayout());
        setBackground(BACKGROUND);
        setupUI();
    }
    
    private void setupUI() {
        // Left sidebar - Friends list
        JPanel sidebar = createSidebar();
        add(sidebar, BorderLayout.WEST);
        
        // Center - Chat area
        JPanel chatPanel = createChatArea();
        add(chatPanel, BorderLayout.CENTER);
        
        // Bottom - Input area
        JPanel inputPanel = createInputArea();
        add(inputPanel, BorderLayout.SOUTH);
    }
    
    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(300, 0));
        sidebar.setBackground(Color.WHITE);
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(226, 232, 240)));
        
        // Top bar with user info
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY);
        topBar.setBorder(new EmptyBorder(15, 20, 15, 20));
        
        userInfoLabel = new JLabel("User");
        userInfoLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        userInfoLabel.setForeground(Color.WHITE);
        topBar.add(userInfoLabel, BorderLayout.WEST);
        
        JButton logoutButton = new JButton("Logout");
        logoutButton.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        logoutButton.setForeground(Color.WHITE);
        logoutButton.setContentAreaFilled(false);
        logoutButton.setBorderPainted(false);
        logoutButton.setFocusPainted(false);
        logoutButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        logoutButton.addActionListener(e -> parent.performLogout());
        topBar.add(logoutButton, BorderLayout.EAST);
        
        sidebar.add(topBar, BorderLayout.NORTH);
        
        // Search/Add friend button
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actionPanel.setBackground(Color.WHITE);
        actionPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JButton addFriendButton = new JButton("➕ Add Friend");
        addFriendButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        addFriendButton.setBackground(PRIMARY);
        addFriendButton.setForeground(Color.WHITE);
        addFriendButton.setFocusPainted(false);
        addFriendButton.setBorderPainted(false);
        addFriendButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        addFriendButton.addActionListener(e -> showAddFriendDialog());
        actionPanel.add(addFriendButton);
        
        sidebar.add(actionPanel, BorderLayout.PAGE_START);
        
        // Friends list
        friendListModel = new DefaultListModel<>();
        friendList = new JList<>(friendListModel);
        friendList.setCellRenderer(new FriendListRenderer());
        friendList.setBackground(SECONDARY);
        friendList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        friendList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onFriendSelected();
            }
        });
        
        JScrollPane scrollPane = new JScrollPane(friendList);
        scrollPane.setBorder(null);
        sidebar.add(scrollPane, BorderLayout.CENTER);
        
        return sidebar;
    }
    
    private JPanel createChatArea() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Color.WHITE);
        
        // Chat header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(226, 232, 240)),
            new EmptyBorder(15, 20, 15, 20)
        ));
        
        statusLabel = new JLabel("Select a friend to start chatting");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        statusLabel.setForeground(TEXT_DARK);
        header.add(statusLabel, BorderLayout.WEST);
        
        panel.add(header, BorderLayout.NORTH);
        
        // Chat messages area
        chatArea = new JTextPane();
        chatArea.setEditable(false);
        chatArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        chatArea.setBackground(BACKGROUND);
        chatArea.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        JScrollPane scrollPane = new JScrollPane(chatArea);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        // Typing indicator
        typingLabel = new JLabel(" ");
        typingLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        typingLabel.setForeground(TEXT_LIGHT);
        typingLabel.setBorder(new EmptyBorder(5, 20, 5, 20));
        panel.add(typingLabel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createInputArea() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setBackground(BACKGROUND);
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        messageField = new JTextField();
        messageField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        messageField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(226, 232, 240), 1),
            new EmptyBorder(12, 15, 12, 15)
        ));
        messageField.setEnabled(false);
        messageField.addActionListener(e -> sendMessage());
        
        // Add typing indicator
        messageField.addKeyListener(new java.awt.event.KeyAdapter() {
            private javax.swing.Timer typingTimer;
            
            @Override
            public void keyTyped(java.awt.event.KeyEvent e) {
                if (selectedFriend != null) {
                    parent.getClientService().sendTypingStart(selectedFriend.getUserId());
                    
                    if (typingTimer != null) {
                        typingTimer.restart();
                    } else {
                        typingTimer = new javax.swing.Timer(2000, ev -> {
                            if (selectedFriend != null) {
                                parent.getClientService().sendTypingStop(selectedFriend.getUserId());
                            }
                        });
                        typingTimer.setRepeats(false);
                        typingTimer.start();
                    }
                }
            }
        });
        
        sendButton = new JButton("Send");
        sendButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        sendButton.setBackground(PRIMARY);
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorderPainted(false);
        sendButton.setPreferredSize(new Dimension(100, 45));
        sendButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        sendButton.setEnabled(false);
        sendButton.addActionListener(e -> sendMessage());
        
        panel.add(messageField, BorderLayout.CENTER);
        panel.add(sendButton, BorderLayout.EAST);
        
        return panel;
    }
    
    public void initialize(User user) {
        this.currentUser = user;
        userInfoLabel.setText(user.getUsername());
        
        // Load friends
        parent.getClientService().loadFriends();
    }
    
    public void updateFriendList(List<User> friends) {
        friendListModel.clear();
        for (User friend : friends) {
            friendListModel.addElement(friend);
        }
    }
    
    private void onFriendSelected() {
        selectedFriend = friendList.getSelectedValue();
        if (selectedFriend != null) {
            statusLabel.setText(selectedFriend.getUsername() + 
                (selectedFriend.isOnline() ? " (Online)" : " (Offline)"));
            messageField.setEnabled(true);
            sendButton.setEnabled(true);
            
            // Load conversation
            loadConversation();
        }
    }
    
    private void loadConversation() {
        chatArea.setText("");
        
        // Check cache first
        if (conversationCache.containsKey(selectedFriend.getUserId())) {
            displayMessages(conversationCache.get(selectedFriend.getUserId()));
        }
        
        // Load from server
        new Thread(() -> {
            List<Message> messages = parent.getClientService()
                .getMessageHistory(selectedFriend.getUserId(), 50);
            
            conversationCache.put(selectedFriend.getUserId(), messages);
            
            SwingUtilities.invokeLater(() -> {
                displayMessages(messages);
            });
        }).start();
    }
    
    private void displayMessages(List<Message> messages) {
        chatArea.setText("");
        
        for (Message msg : messages) {
            appendMessage(msg);
        }
    }
    
    private void appendMessage(Message message) {
        try {
            var doc = chatArea.getStyledDocument();
            var style = chatArea.addStyle("Style", null);
            
            boolean isOwn = message.getSenderId() == currentUser.getUserId();
            
            // Sender name and time
            javax.swing.text.StyleConstants.setBold(style, true);
            javax.swing.text.StyleConstants.setForeground(style, 
                isOwn ? PRIMARY : TEXT_DARK);
            doc.insertString(doc.getLength(), 
                isOwn ? "You" : (message.getSenderUsername() != null ? message.getSenderUsername() : "Friend"), 
                style);
            
            javax.swing.text.StyleConstants.setBold(style, false);
            javax.swing.text.StyleConstants.setForeground(style, TEXT_LIGHT);
            javax.swing.text.StyleConstants.setFontSize(style, 11);
            doc.insertString(doc.getLength(), "  " + message.getFormattedTime() + "\n", style);
            
            // Message content
            javax.swing.text.StyleConstants.setForeground(style, TEXT_DARK);
            javax.swing.text.StyleConstants.setFontSize(style, 14);
            doc.insertString(doc.getLength(), message.getContent() + "\n\n", style);
            
            chatArea.setCaretPosition(doc.getLength());
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void sendMessage() {
        String text = messageField.getText().trim();
        if (text.isEmpty() || selectedFriend == null) return;
        
        // Send via WebSocket
        parent.getClientService().sendMessage(
            selectedFriend.getUserId(), 
            text, 
            Message.MessageType.TEXT, 
            null
        );
        
        // Display locally
        Message localMsg = new Message(Message.MessageType.TEXT, text);
        localMsg.setSenderId(currentUser.getUserId());
        localMsg.setReceiverId(selectedFriend.getUserId());
        localMsg.setTimestamp(java.time.LocalDateTime.now());
        appendMessage(localMsg);
        
        // Add to cache
        if (!conversationCache.containsKey(selectedFriend.getUserId())) {
            conversationCache.put(selectedFriend.getUserId(), new java.util.ArrayList<>());
        }
        conversationCache.get(selectedFriend.getUserId()).add(localMsg);
        
        messageField.setText("");
    }
    
    public void handleIncomingMessage(Message message) {
        // Add to cache
        int otherUserId = message.getSenderId() == currentUser.getUserId() ? 
            message.getReceiverId() : message.getSenderId();
        
        if (!conversationCache.containsKey(otherUserId)) {
            conversationCache.put(otherUserId, new java.util.ArrayList<>());
        }
        conversationCache.get(otherUserId).add(message);
        
        // If this conversation is currently open, display the message
        if (selectedFriend != null && otherUserId == selectedFriend.getUserId()) {
            appendMessage(message);
        }
    }
    
    public void showTypingIndicator(int userId) {
        if (selectedFriend != null && selectedFriend.getUserId() == userId) {
            typingLabel.setText(selectedFriend.getUsername() + " is typing...");
        }
    }
    
    public void hideTypingIndicator(int userId) {
        if (selectedFriend != null && selectedFriend.getUserId() == userId) {
            typingLabel.setText(" ");
        }
    }
    
    public void updateFriendPresence(int userId, boolean isOnline) {
        // Update friend in list
        for (int i = 0; i < friendListModel.size(); i++) {
            User friend = friendListModel.get(i);
            if (friend.getUserId() == userId) {
                friend.setOnline(isOnline);
                friendListModel.set(i, friend); // Trigger repaint
                
                // Update status if this friend is selected
                if (selectedFriend != null && selectedFriend.getUserId() == userId) {
                    statusLabel.setText(friend.getUsername() + 
                        (isOnline ? " (Online)" : " (Offline)"));
                }
                break;
            }
        }
    }
    
    public void showFriendRequest(FriendRequest request) {
        int result = JOptionPane.showConfirmDialog(
            this,
            "Friend request from: " + request.getSenderUsername() + "\nAccept?",
            "Friend Request",
            JOptionPane.YES_NO_OPTION
        );
        
        if (result == JOptionPane.YES_OPTION) {
            new Thread(() -> {
                parent.getClientService().acceptFriendRequest(request.getRequestId());
            }).start();
        }
    }
    
    private void showAddFriendDialog() {
        String email = JOptionPane.showInputDialog(
            this,
            "Enter friend's email:",
            "Add Friend",
            JOptionPane.PLAIN_MESSAGE
        );
        
        if (email != null && !email.trim().isEmpty()) {
            new Thread(() -> {
                boolean success = parent.getClientService().sendFriendRequest(email.trim());
                SwingUtilities.invokeLater(() -> {
                    if (success) {
                        JOptionPane.showMessageDialog(this, 
                            "Friend request sent!", 
                            "Success", 
                            JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(this, 
                            "Failed to send friend request", 
                            "Error", 
                            JOptionPane.ERROR_MESSAGE);
                    }
                });
            }).start();
        }
    }
    
    // Friend list cell renderer
    private static class FriendListRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                int index, boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                list, value, index, isSelected, cellHasFocus);
            
            if (value instanceof User) {
                User user = (User) value;
                String status = user.isOnline() ? "●" : "○";
                label.setText(status + " " + user.getUsername());
                label.setBorder(new EmptyBorder(12, 15, 12, 15));
                label.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                
                if (isSelected) {
                    label.setBackground(PRIMARY);
                    label.setForeground(Color.WHITE);
                } else {
                    label.setBackground(SECONDARY);
                    label.setForeground(TEXT_DARK);
                }
            }
            
            return label;
        }
    }
}