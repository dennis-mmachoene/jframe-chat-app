package server.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Database configuration and connection pool management using HikariCP
 */
public class DatabaseConfig {
    private static DatabaseConfig instance;
    private HikariDataSource dataSource;
    
    private DatabaseConfig() {
        initializeDataSource();
    }
    
    public static synchronized DatabaseConfig getInstance() {
        if (instance == null) {
            instance = new DatabaseConfig();
        }
        return instance;
    }
    
    private void initializeDataSource() {
        Properties props = loadProperties();
        
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(props.getProperty("db.url", "jdbc:postgresql://localhost:5432/chatapp"));
        config.setUsername(props.getProperty("db.username", "postgres"));
        config.setPassword(props.getProperty("db.password", "password"));
        config.setDriverClassName("org.postgresql.Driver");
        
        // Connection pool settings
        config.setMaximumPoolSize(Integer.parseInt(props.getProperty("db.pool.maxSize", "10")));
        config.setMinimumIdle(Integer.parseInt(props.getProperty("db.pool.minIdle", "2")));
        config.setConnectionTimeout(Long.parseLong(props.getProperty("db.pool.connectionTimeout", "30000")));
        config.setIdleTimeout(Long.parseLong(props.getProperty("db.pool.idleTimeout", "600000")));
        config.setMaxLifetime(Long.parseLong(props.getProperty("db.pool.maxLifetime", "1800000")));
        
        // Connection test query
        config.setConnectionTestQuery("SELECT 1");
        
        // Pool name
        config.setPoolName("ChatApp-DB-Pool");
        
        // Performance settings
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        
        dataSource = new HikariDataSource(config);
        
        System.out.println("✓ Database connection pool initialized");
        System.out.println("  URL: " + config.getJdbcUrl());
        System.out.println("  Max pool size: " + config.getMaximumPoolSize());
    }
    
    private Properties loadProperties() {
        Properties props = new Properties();
        
        // Try to load from config file
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input != null) {
                props.load(input);
                System.out.println("✓ Loaded configuration from config.properties");
            }
        } catch (IOException e) {
            System.out.println("⚠ config.properties not found, using defaults");
        }
        
        // Override with environment variables if present
        String dbUrl = System.getenv("DB_URL");
        if (dbUrl != null) props.setProperty("db.url", dbUrl);
        
        String dbUser = System.getenv("DB_USERNAME");
        if (dbUser != null) props.setProperty("db.username", dbUser);
        
        String dbPass = System.getenv("DB_PASSWORD");
        if (dbPass != null) props.setProperty("db.password", dbPass);
        
        return props;
    }
    
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }
    
    public DataSource getDataSource() {
        return dataSource;
    }
    
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            System.out.println("✓ Database connection pool closed");
        }
    }
    
    // Test connection
    public boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            System.err.println("✗ Database connection test failed: " + e.getMessage());
            return false;
        }
    }
}