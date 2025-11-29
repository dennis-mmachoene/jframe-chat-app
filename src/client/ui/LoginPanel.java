package client.ui;

import client.ChatClientGUI;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Login and registration panel
 */
public class LoginPanel extends JPanel {
    private static final Color PRIMARY = new Color(37, 99, 235);
    private static final Color BACKGROUND = new Color(248, 250, 252);
    private static final Color TEXT_DARK = new Color(15, 23, 42);
    
    private final ChatClientGUI parent;
    private JTextField emailField;
    private JPasswordField passwordField;
    private JTextField usernameField;
    private JLabel errorLabel;
    private boolean isRegisterMode = false;
    private JButton toggleButton;
    private JButton actionButton;
    private JPanel formPanel;
    
    public LoginPanel(ChatClientGUI parent) {
        this.parent = parent;
        setLayout(new GridBagLayout());
        setBackground(BACKGROUND);
        
        setupUI();
    }
    
    private void setupUI() {
        JPanel containerPanel = new JPanel();
        containerPanel.setLayout(new BoxLayout(containerPanel, BoxLayout.Y_AXIS));
        containerPanel.setBackground(Color.WHITE);
        containerPanel.setBorder(new EmptyBorder(40, 50, 40, 50));
        containerPanel.setPreferredSize(new Dimension(450, 550));
        
        // Title
        JLabel titleLabel = new JLabel("💬 Welcome to Chat");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        titleLabel.setForeground(TEXT_DARK);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        containerPanel.add(titleLabel);
        
        containerPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        
        JLabel subtitleLabel = new JLabel("Sign in to continue");
        subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subtitleLabel.setForeground(new Color(100, 116, 139));
        subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        containerPanel.add(subtitleLabel);
        
        containerPanel.add(Box.createRigidArea(new Dimension(0, 40)));
        
        // Form panel
        formPanel = new JPanel();
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setBackground(Color.WHITE);
        formPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        
        buildLoginForm();
        
        containerPanel.add(formPanel);
        
        containerPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        
        // Error label
        errorLabel = new JLabel(" ");
        errorLabel.setForeground(Color.RED);
        errorLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        containerPanel.add(errorLabel);
        
        containerPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        
        // Action button
        actionButton = new JButton("Sign In");
        actionButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        actionButton.setBackground(PRIMARY);
        actionButton.setForeground(Color.WHITE);
        actionButton.setFocusPainted(false);
        actionButton.setBorderPainted(false);
        actionButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        actionButton.setMaximumSize(new Dimension(350, 45));
        actionButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        actionButton.addActionListener(e -> performAction());
        containerPanel.add(actionButton);
        
        containerPanel.add(Box.createRigidArea(new Dimension(0, 20)));
        
        // Toggle button
        toggleButton = new JButton("Don't have an account? Sign Up");
        toggleButton.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        toggleButton.setForeground(PRIMARY);
        toggleButton.setContentAreaFilled(false);
        toggleButton.setBorderPainted(false);
        toggleButton.setFocusPainted(false);
        toggleButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        toggleButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        toggleButton.addActionListener(e -> toggleMode());
        containerPanel.add(toggleButton);
        
        add(containerPanel);
    }
    
    private void buildLoginForm() {
        formPanel.removeAll();
        
        // Email field
        JLabel emailLabel = new JLabel("Email");
        emailLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        emailLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        formPanel.add(emailLabel);
        
        formPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        
        emailField = new JTextField(20);
        emailField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        emailField.setMaximumSize(new Dimension(350, 40));
        emailField.setAlignmentX(Component.LEFT_ALIGNMENT);
        formPanel.add(emailField);
        
        formPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        
        // Username field (only for register)
        if (isRegisterMode) {
            JLabel usernameLabel = new JLabel("Username");
            usernameLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
            usernameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            formPanel.add(usernameLabel);
            
            formPanel.add(Box.createRigidArea(new Dimension(0, 5)));
            
            usernameField = new JTextField(20);
            usernameField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            usernameField.setMaximumSize(new Dimension(350, 40));
            usernameField.setAlignmentX(Component.LEFT_ALIGNMENT);
            formPanel.add(usernameField);
            
            formPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        }
        
        // Password field
        JLabel passwordLabel = new JLabel("Password");
        passwordLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        passwordLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        formPanel.add(passwordLabel);
        
        formPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        
        passwordField = new JPasswordField(20);
        passwordField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        passwordField.setMaximumSize(new Dimension(350, 40));
        passwordField.setAlignmentX(Component.LEFT_ALIGNMENT);
        passwordField.addActionListener(e -> performAction());
        formPanel.add(passwordField);
        
        formPanel.revalidate();
        formPanel.repaint();
    }
    
    private void toggleMode() {
        isRegisterMode = !isRegisterMode;
        
        if (isRegisterMode) {
            actionButton.setText("Sign Up");
            toggleButton.setText("Already have an account? Sign In");
        } else {
            actionButton.setText("Sign In");
            toggleButton.setText("Don't have an account? Sign Up");
        }
        
        buildLoginForm();
        errorLabel.setText(" ");
    }
    
    private void performAction() {
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());
        
        if (email.isEmpty() || password.isEmpty()) {
            showError("Please fill in all fields");
            return;
        }
        
        errorLabel.setText(" ");
        actionButton.setEnabled(false);
        actionButton.setText(isRegisterMode ? "Signing up..." : "Signing in...");
        
        if (isRegisterMode) {
            String username = usernameField.getText().trim();
            if (username.isEmpty()) {
                showError("Please enter a username");
                actionButton.setEnabled(true);
                actionButton.setText("Sign Up");
                return;
            }
            parent.performRegister(email, username, password);
        } else {
            parent.performLogin(email, password);
        }
        
        // Re-enable button after 2 seconds
        Timer timer = new Timer(2000, e -> {
            actionButton.setEnabled(true);
            actionButton.setText(isRegisterMode ? "Sign Up" : "Sign In");
        });
        timer.setRepeats(false);
        timer.start();
    }
    
    public void showError(String message) {
        errorLabel.setText(message);
    }
    
    public void clearFields() {
        emailField.setText("");
        passwordField.setText("");
        if (usernameField != null) {
            usernameField.setText("");
        }
        errorLabel.setText(" ");
    }
}