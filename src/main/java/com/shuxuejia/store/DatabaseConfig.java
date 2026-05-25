package com.shuxuejia.store;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * MySQL 数据库连接管理
 * 配置方式（优先级从高到低）：
 *   1. classpath:application.properties  （推荐，直接编辑文件填入密码）
 *   2. 环境变量：  DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD
 *   3. 系统属性：  db.host, db.port, db.name, db.user, db.password
 *   4. 默认值：    127.0.0.1 / 3306 / learning_assistant / root / 空密码
 */
public class DatabaseConfig {

    private static final Properties PROPS = loadProperties();

    private static final String HOST = getConfig("DB_HOST", "db.host", "127.0.0.1");
    private static final String PORT = getConfig("DB_PORT", "db.port", "3306");
    private static final String NAME = getConfig("DB_NAME", "db.name", "learning_assistant");
    private static final String USER = getConfig("DB_USER", "db.user", "root");
    private static final String PASSWORD = getConfig("DB_PASSWORD", "db.password", "");

    private static final String URL =
            "jdbc:mysql://" + HOST + ":" + PORT + "/" + NAME
                    + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("[数据库] MySQL 驱动加载失败: " + e.getMessage());
        }
    }

    /** 从 classpath 加载 application.properties */
    private static Properties loadProperties() {
        Properties p = new Properties();
        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                p.load(in);
                System.out.println("[数据库] 已从 classpath 加载 application.properties");
            } else {
                System.out.println("[数据库] 未找到 application.properties，使用环境变量/默认配置");
            }
        } catch (IOException e) {
            System.err.println("[数据库] 读取 application.properties 失败: " + e.getMessage());
        }
        return p;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    /** 测试数据库连接是否可用 */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            System.err.println("[数据库] 连接测试失败: " + e.getMessage());
            System.err.println("[数据库] 连接信息: " + URL + "  用户: " + USER);
            return false;
        }
    }

    /** 打印当前数据库连接信息（密码隐藏） */
    public static String info() {
        return "MySQL [" + HOST + ":" + PORT + "/" + NAME + "] 用户=" + USER + " | 连接=" + (testConnection() ? "OK" : "FAIL");
    }

    /**
     * 按优先级获取配置：
     *   1. application.properties（最高）
     *   2. 系统属性 System.getProperty()
     *   3. 环境变量 System.getenv()
     *   4. 默认值（最低）
     */
    private static String getConfig(String envKey, String propKey, String defaultVal) {
        // 1. 从 Properties 文件读取
        String val = PROPS.getProperty(propKey);
        if (val != null && !val.isEmpty()) return val;
        // 2. 系统属性
        val = System.getProperty(propKey);
        if (val != null && !val.isEmpty()) return val;
        // 3. 环境变量
        val = System.getenv(envKey);
        if (val != null && !val.isEmpty()) return val;
        // 4. 默认值
        return defaultVal;
    }
}
