package com.shuxuejia.service;

import com.shuxuejia.store.DatabaseConfig;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.sql.*;
import java.util.*;

/**
 * 用户认证服务：注册、登录、Token 验证
 */
public class UserService {

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 初始化数据库表（幂等操作，首次启动时调用）
     */
    public static void initTables() {
        String sqlUsers = "CREATE TABLE IF NOT EXISTS users (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY," +
                "username VARCHAR(50) NOT NULL UNIQUE," +
                "password_hash VARCHAR(255) NOT NULL," +
                "email VARCHAR(100) DEFAULT ''," +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

        String sqlSessions = "CREATE TABLE IF NOT EXISTS user_sessions (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY," +
                "user_id BIGINT NOT NULL," +
                "token VARCHAR(128) NOT NULL UNIQUE," +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "expires_at TIMESTAMP NOT NULL," +
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sqlUsers);
            stmt.execute(sqlSessions);
            System.out.println("[数据库] 用户表初始化完成");
        } catch (SQLException e) {
            System.err.println("[数据库] 表初始化失败: " + e.getMessage());
        }
    }

    /**
     * 用户注册
     */
    public static Map<String, Object> register(String username, String password, String email) {
        Map<String, Object> result = new HashMap<>();

        // 参数校验
        if (username == null || username.trim().length() < 2 || username.trim().length() > 50) {
            result.put("success", false);
            result.put("message", "用户名需 2-50 个字符");
            return result;
        }
        if (password == null || password.length() < 6 || password.length() > 100) {
            result.put("success", false);
            result.put("message", "密码需 6-100 个字符");
            return result;
        }

        username = username.trim();
        email = email != null ? email.trim() : "";

        String sql = "INSERT INTO users (username, password_hash, email) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            String hash = hashPassword(password);
            ps.setString(1, username);
            ps.setString(2, hash);
            ps.setString(3, email);
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                long userId = keys.getLong(1);
                String token = createSession(conn, userId);
                result.put("success", true);
                result.put("message", "注册成功");
                result.put("token", token);
                result.put("user", buildUserInfo(userId, username, email));
            } else {
                result.put("success", false);
                result.put("message", "注册失败，请重试");
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate entry")) {
                result.put("success", false);
                result.put("message", "用户名已存在，请换一个");
            } else {
                result.put("success", false);
                result.put("message", "服务器错误: " + e.getMessage());
            }
        }
        return result;
    }

    /**
     * 用户登录
     */
    public static Map<String, Object> login(String username, String password) {
        Map<String, Object> result = new HashMap<>();

        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            result.put("success", false);
            result.put("message", "用户名和密码不能为空");
            return result;
        }

        username = username.trim();
        String sql = "SELECT id, username, email, password_hash FROM users WHERE username = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String storedHash = rs.getString("password_hash");
                if (verifyPassword(password, storedHash)) {
                    long userId = rs.getLong("id");
                    String token = createSession(conn, userId);
                    result.put("success", true);
                    result.put("message", "登录成功");
                    result.put("token", token);
                    result.put("user", buildUserInfo(userId, rs.getString("username"), rs.getString("email")));
                } else {
                    result.put("success", false);
                    result.put("message", "密码错误");
                }
            } else {
                result.put("success", false);
                result.put("message", "用户名不存在");
            }
        } catch (SQLException e) {
            result.put("success", false);
            result.put("message", "服务器错误: " + e.getMessage());
        }
        return result;
    }

    /**
     * 验证 Token 是否有效，返回用户信息（null = 无效）
     */
    public static Map<String, Object> validateToken(String token) {
        if (token == null || token.isEmpty()) return null;

        String sql = "SELECT u.id, u.username, u.email FROM users u " +
                "JOIN user_sessions s ON u.id = s.user_id " +
                "WHERE s.token = ? AND s.expires_at > NOW()";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, token);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return buildUserInfo(rs.getLong("id"), rs.getString("username"), rs.getString("email"));
            }
        } catch (SQLException e) {
            System.err.println("[认证] Token 验证失败: " + e.getMessage());
        }
        return null;
    }

    /**
     * 登出（删除 session）
     */
    public static void logout(String token) {
        if (token == null || token.isEmpty()) return;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM user_sessions WHERE token = ?")) {
            ps.setString(1, token);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[认证] 登出失败: " + e.getMessage());
        }
    }

    // ==================== 内部方法 ====================

    /** 创建会话 Token（有效期 7 天） */
    private static String createSession(Connection conn, long userId) throws SQLException {
        String token = UUID.randomUUID().toString().replace("-", "");
        String sql = "INSERT INTO user_sessions (user_id, token, expires_at) VALUES (?, ?, DATE_ADD(NOW(), INTERVAL 7 DAY))";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, token);
            ps.executeUpdate();
        }
        return token;
    }

    private static Map<String, Object> buildUserInfo(long id, String username, String email) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", id);
        user.put("username", username);
        user.put("email", email != null ? email : "");
        return user;
    }

    /** PBKDF2 密码哈希 */
    private static String hashPassword(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, 600000, 256);
        // salt(hex) : hash(hex)
        return bytesToHex(salt) + ":" + bytesToHex(hash);
    }

    /** 验证密码 */
    private static boolean verifyPassword(String password, String stored) {
        String[] parts = stored.split(":");
        if (parts.length != 2) return false;
        byte[] salt = hexToBytes(parts[0]);
        byte[] hash = pbkdf2(password.toCharArray(), salt, 600000, 256);
        return MessageDigestEquals(hash, hexToBytes(parts[1]));
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLength) {
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            KeySpec spec = new PBEKeySpec(password, salt, iterations, keyLength);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new RuntimeException("PBKDF2 加密失败", e);
        }
    }

    /** 常量时间比对，防止时序攻击 */
    private static boolean MessageDigestEquals(byte[] a, byte[] b) {
        if (a.length != b.length) return false;
        int diff = 0;
        for (int i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
        return diff == 0;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }
}
