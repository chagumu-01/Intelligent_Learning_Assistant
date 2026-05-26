package com.shuxuejia.server;

import com.shuxuejia.service.CozeChatHandler;
import com.shuxuejia.service.LearningAssistantService;
import com.shuxuejia.service.UserService;
import com.shuxuejia.store.AppStateStore;
import com.shuxuejia.store.DatabaseConfig;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class AppServer {
    private final HttpServer server;

    public AppServer(int port) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        AppStateStore store = new AppStateStore();
        LearningAssistantService service = new LearningAssistantService(store);
        CozeChatHandler cozeHandler = new CozeChatHandler(service, store);

        // Health check
        server.createContext("/api/health", exchange -> writeJson(exchange, 200, service.health()));

        // Dashboard
        server.createContext("/api/dashboard", exchange -> writeJson(exchange, 200, service.dashboard()));

        // Learning report
        server.createContext("/api/report", exchange -> writeJson(exchange, 200, service.report()));

        // History
        server.createContext("/api/history", exchange -> writeJson(exchange, 200, service.history()));

        // Profile (GET/POST)
        server.createContext("/api/profile", exchange -> {
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.getProfile());
            } else if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.saveProfile(readBodyMap(exchange)));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // AI Solve (POST)
        server.createContext("/api/solve", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.solve(readBodyMap(exchange)));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // Text Summary (POST)
        server.createContext("/api/summaries", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.summarize(readBodyMap(exchange)));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // Learning Plan (POST)
        server.createContext("/api/plan", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.generatePlan(readBodyMap(exchange)));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // Mistakes (GET/POST/DELETE)
        server.createContext("/api/mistakes", exchange -> {
            String method = exchange.getRequestMethod();
            if ("GET".equalsIgnoreCase(method)) {
                writeJson(exchange, 200, service.listMistakes());
            } else if ("POST".equalsIgnoreCase(method)) {
                writeJson(exchange, 200, service.saveMistake(readBodyMap(exchange)));
            } else if ("DELETE".equalsIgnoreCase(method)) {
                String path = exchange.getRequestURI().getPath();
                String[] parts = path.split("/");
                String id = parts.length > 3 ? parts[3] : "";
                writeJson(exchange, 200, service.deleteMistake(id));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // Reset records (POST)
        server.createContext("/api/reset", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.resetRecords());
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // AI Chat (POST/GET)
        server.createContext("/api/chat", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.chat(readBodyMap(exchange)));
            } else if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.getChatHistory());
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // Mind Map (POST)
        server.createContext("/api/mindmap", exchange -> {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.generateMindMap(readBodyMap(exchange)));
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // ========== 扣子 Coze 代理（密钥仅存服务端） ==========
        server.createContext("/api/coze/status", exchange -> {
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, cozeHandler.connectionStatus());
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        server.createContext("/api/coze/config", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, cozeHandler.config());
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        server.createContext("/api/coze/token", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())
                    && !"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            try {
                writeJson(exchange, 200, cozeHandler.token());
            } catch (IOException e) {
                Map<String, Object> err = new HashMap<>();
                err.put("code", 1);
                err.put("msg", e.getMessage());
                writeJson(exchange, 500, err);
            }
        });

        server.createContext("/api/coze/chat/stream", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            cozeHandler.handleStream(exchange, readBodyMap(exchange));
        });

        server.createContext("/api/coze/report/analysis", exchange -> {
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 200, service.getLastReportAnalysis());
            } else {
                writeMethodNotAllowed(exchange);
            }
        });

        // ========== 认证接口 ==========

        // 注册 POST /api/auth/register
        server.createContext("/api/auth/register", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            Map<String, Object> body = readBodyMap(exchange);
            String username = (String) body.getOrDefault("username", "");
            String password = (String) body.getOrDefault("password", "");
            String email = (String) body.getOrDefault("email", "");
            Map<String, Object> result = UserService.register(username, password, email);
            int status = Boolean.TRUE.equals(result.get("success")) ? 200 : 400;
            writeJson(exchange, status, result);
        });

        // 登录 POST /api/auth/login
        server.createContext("/api/auth/login", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            Map<String, Object> body = readBodyMap(exchange);
            String username = (String) body.getOrDefault("username", "");
            String password = (String) body.getOrDefault("password", "");
            Map<String, Object> result = UserService.login(username, password);
            int status = Boolean.TRUE.equals(result.get("success")) ? 200 : 401;
            writeJson(exchange, status, result);
        });

        // 获取当前用户 GET /api/auth/me
        server.createContext("/api/auth/me", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            String token = getAuthToken(exchange);
            Map<String, Object> user = UserService.validateToken(token);
            if (user != null) {
                writeJson(exchange, 200, user);
            } else {
                Map<String, Object> err = new HashMap<>();
                err.put("success", false);
                err.put("message", "未登录或登录已过期");
                writeJson(exchange, 401, err);
            }
        });

        // 登出 POST /api/auth/logout
        server.createContext("/api/auth/logout", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 204, null);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeMethodNotAllowed(exchange);
                return;
            }
            String token = getAuthToken(exchange);
            UserService.logout(token);
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "已退出登录");
            writeJson(exchange, 200, result);
        });

        // Static files
        server.createContext("/", new StaticHandler());
        server.setExecutor(Executors.newCachedThreadPool());
    }

    public void start() {
        // 初始化数据库连接和用户表
        System.out.println("[启动] 正在连接数据库...");
        if (DatabaseConfig.testConnection()) {
            UserService.initTables();
            System.out.println("[启动] " + DatabaseConfig.info());
        } else {
            System.out.println("[启动] 警告：MySQL 数据库不可用，登录/注册功能将无法使用");
            System.out.println("[启动] 请确保 MySQL 已启动，并已创建数据库 learning_assistant");
            System.out.println("[启动] 配置方式：设置环境变量 DB_HOST、DB_PORT、DB_NAME、DB_USER、DB_PASSWORD");
        }

        server.start();
        System.out.println("===========================================");
        System.out.println("  基于AI的智能学习助手  v1.0");
        System.out.println("  http://localhost:8080");
        System.out.println("  Coze: 设置环境变量 COZE_PAT_TOKEN 启用扣子 AI（推荐）");
        System.out.println("  AI API: 或设置 AI_API_KEY 启用 OpenAI 兼容接口");
        System.out.println("===========================================");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readBodyMap(HttpExchange exchange) throws IOException {
        String body = readBody(exchange);
        if (body.trim().isEmpty()) return new HashMap<>();
        Object parsed = JsonUtils.parse(body);
        if (parsed instanceof Map) return (Map<String, Object>) parsed;
        return new HashMap<>();
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeJson(HttpExchange exchange, int status, Object data) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=UTF-8");
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Authorization");
        headers.set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        headers.set("Cache-Control", "no-cache");
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        byte[] bytes = JsonUtils.stringify(data).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void writeMethodNotAllowed(HttpExchange exchange) throws IOException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("error", "Method not allowed");
        writeJson(exchange, 405, payload);
    }

    /** 从请求头中提取 Bearer Token */
    private static String getAuthToken(HttpExchange exchange) {
        String auth = exchange.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7);
        }
        return null;
    }

    private static class StaticHandler implements HttpHandler {
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (path == null || "/".equals(path)) path = "/index.html";

            String resourcePath = "static" + path;
            try (InputStream in = AppServer.class.getClassLoader().getResourceAsStream(resourcePath)) {
                if (in == null) {
                    String msg = "{\"error\":\"404 Not Found\",\"path\":\"" + path + "\"}";
                    byte[] notFound = msg.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                    exchange.sendResponseHeaders(404, notFound.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(notFound);
                    }
                    return;
                }
                byte[] bytes = toBytes(in);
                Headers headers = exchange.getResponseHeaders();
                String contentType = getMimeType(resourcePath);
                headers.set("Content-Type", contentType);
                headers.set("Cache-Control", "no-cache");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
        }

        private byte[] toBytes(InputStream in) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            return out.toByteArray();
        }

        private String getMimeType(String path) {
            String lower = path.toLowerCase();
            if (lower.endsWith(".html") || lower.endsWith(".htm")) return "text/html; charset=UTF-8";
            if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
            if (lower.endsWith(".js")) return "application/javascript; charset=UTF-8";
            if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
            if (lower.endsWith(".png")) return "image/png";
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
            if (lower.endsWith(".gif")) return "image/gif";
            if (lower.endsWith(".svg")) return "image/svg+xml";
            if (lower.endsWith(".ico")) return "image/x-icon";
            if (lower.endsWith(".woff2")) return "font/woff2";
            if (lower.endsWith(".woff")) return "font/woff";
            if (lower.endsWith(".ttf")) return "font/ttf";
            return "application/octet-stream";
        }
    }
}
