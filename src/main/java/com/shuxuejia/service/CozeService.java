package com.shuxuejia.service;

import com.shuxuejia.server.JsonUtils;

import java.io.*;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 扣子（Coze）Open API 客户端。PAT 仅存于服务端环境变量，禁止下发到前端。
 */
public class CozeService {
    private static final Properties PROPS = loadProperties();
    private static final CozeService INSTANCE = new CozeService();

    private final String patToken;
    private final String botId;
    private final String apiBase;

    public interface StreamListener {
        void onConversationId(String conversationId);

        void onDelta(String text);

        void onComplete(String fullText, String conversationId);

        void onError(String message);
    }

    private CozeService() {
        this.patToken = getConfig("COZE_PAT_TOKEN", "coze.pat.token", "");
        this.botId = getConfig("COZE_BOT_ID", "coze.bot.id", "7644162563051896859");
        this.apiBase = getConfig("COZE_API_BASE", "coze.api.base", "https://api.coze.cn");
        if (isEnabled()) {
            System.out.println("[Coze] 已加载配置，Bot ID=" + botId);
        }
    }

    private static Properties loadProperties() {
        Properties p = new Properties();
        try (InputStream in = CozeService.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                p.load(in);
            }
        } catch (IOException ignored) {
        }
        return p;
    }

    private static String getConfig(String envKey, String propKey, String defaultVal) {
        String val = PROPS.getProperty(propKey);
        if (val != null && !val.trim().isEmpty()) return val.trim();
        val = System.getProperty(propKey);
        if (val != null && !val.trim().isEmpty()) return val.trim();
        val = System.getenv(envKey);
        if (val != null && !val.trim().isEmpty()) return val.trim();
        return defaultVal;
    }

    public static CozeService getInstance() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return patToken != null && !patToken.trim().isEmpty();
    }

    public String getBotId() {
        return botId;
    }

    /** 返回 null 表示连接正常，否则为错误说明 */
    public String probeConnection() {
        if (!isEnabled()) {
            return "未配置 COZE_PAT_TOKEN";
        }
        final String[] error = {null};
        chatStream("probe_user", "", "ping", new StreamListener() {
            @Override
            public void onConversationId(String conversationId) { }

            @Override
            public void onDelta(String text) { }

            @Override
            public void onComplete(String fullText, String conversationId) { }

            @Override
            public void onError(String message) {
                error[0] = message;
            }
        });
        return error[0];
    }

    /** Web Chat SDK 后端鉴权：用 PAT 换取短期 access_token */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createOAuthToken() throws IOException {
        URL url = new URL(apiBase + "/api/permission/oauth2/token");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        conn.setRequestProperty("Authorization", "Bearer " + patToken);
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("duration_seconds", 86399);
        body.put("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");

        byte[] payload = JsonUtils.stringify(body).getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }

        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String resp = is == null ? "" : new String(readAllBytes(is), StandardCharsets.UTF_8);
        if (code != 200) {
            throw new IOException("Coze OAuth 失败(" + code + "): " + resp);
        }

        Object parsed = JsonUtils.parse(resp);
        if (!(parsed instanceof Map)) {
            throw new IOException("Coze OAuth 响应解析失败");
        }
        Map<String, Object> root = (Map<String, Object>) parsed;
        Object data = root.get("data");
        if (data instanceof Map) {
            return (Map<String, Object>) data;
        }
        return root;
    }

    /**
     * 流式对话，转发扣子 SSE 事件。
     */
    public void chatStream(String userId, String conversationId, String userMessage, StreamListener listener) {
        if (!isEnabled()) {
            listener.onError("未配置 COZE_PAT_TOKEN");
            return;
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiBase + "/v3/chat");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + patToken);
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(120000);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("bot_id", botId);
            body.put("user_id", userId);
            body.put("stream", true);
            body.put("auto_save_history", true);
            if (conversationId != null && !conversationId.trim().isEmpty()) {
                body.put("conversation_id", conversationId);
            }

            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("role", "user");
            msg.put("content", userMessage);
            msg.put("content_type", "text");
            body.put("additional_messages", java.util.Collections.singletonList(msg));

            byte[] payload = JsonUtils.stringify(body).getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }

            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (is == null) {
                listener.onError("Coze 接口无响应(" + code + ")");
                return;
            }

            String contentType = conn.getContentType();
            if (contentType != null && contentType.contains("application/json")) {
                String responseBody = new String(readAllBytes(is), StandardCharsets.UTF_8);
                handleJsonResponse(responseBody, code, listener);
                return;
            }
            if (code != 200) {
                String err = new String(readAllBytes(is), StandardCharsets.UTF_8);
                listener.onError("Coze 对话失败(" + code + "): " + err);
                return;
            }

            parseSseStream(is, listener);
        } catch (Exception e) {
            listener.onError("Coze 连接异常: " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void handleJsonResponse(String body, int httpCode, StreamListener listener) {
        try {
            Object parsed = JsonUtils.parse(body);
            if (!(parsed instanceof Map)) {
                listener.onError("Coze 响应解析失败(" + httpCode + ")");
                return;
            }
            Map<String, Object> root = (Map<String, Object>) parsed;
            Object codeObj = root.get("code");
            if (codeObj != null) {
                int apiCode = toInt(codeObj);
                if (apiCode != 0) {
                    listener.onError(formatApiError(apiCode, text(root.get("msg"), body)));
                    return;
                }
            }
            Object data = root.get("data");
            if (data instanceof Map) {
                Object content = ((Map<?, ?>) data).get("content");
                String text = stringifyContent(content);
                if (text != null && !text.isEmpty()) {
                    listener.onComplete(text, text(root.get("conversation_id"), ""));
                    return;
                }
            }
            listener.onError("Coze 未返回对话内容，请检查 Bot 是否已发布到 API 渠道");
        } catch (Exception e) {
            listener.onError("Coze 响应异常: " + e.getMessage());
        }
    }

    private static String formatApiError(int code, String msg) {
        if (code == 4015) {
            return "Bot 未发布到「API」渠道。请登录 coze.cn → 进入你的 Bot → 发布 → 勾选「Agent as API」后重试。";
        }
        return "扣子 API 错误(" + code + "): " + msg;
    }

    private static int toInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception e) {
            return -1;
        }
    }

    private static String text(Object value, String fallback) {
        return value == null || value.toString().trim().isEmpty() ? fallback : value.toString().trim();
    }

    @SuppressWarnings("unchecked")
    private void parseSseStream(InputStream is, StreamListener listener) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        String line;
        String currentEvent = "";
        StringBuilder full = new StringBuilder();
        String conversationId = null;

        while ((line = reader.readLine()) != null) {
            if (line.startsWith("event:")) {
                currentEvent = line.substring(6).trim();
                continue;
            }
            if (!line.startsWith("data:")) {
                continue;
            }
            String data = line.substring(5).trim();
            if (data.isEmpty() || "[DONE]".equals(data)) {
                continue;
            }

            Object parsed;
            try {
                parsed = JsonUtils.parse(data);
            } catch (Exception e) {
                continue;
            }
            if (!(parsed instanceof Map)) {
                continue;
            }
            Map<String, Object> event = (Map<String, Object>) parsed;

            Object conv = event.get("conversation_id");
            if (conv != null && !conv.toString().isEmpty()) {
                conversationId = conv.toString();
                listener.onConversationId(conversationId);
            }

            String delta = extractMessageContent(event, currentEvent);
            if (delta != null && !delta.isEmpty()) {
                if (isDeltaEvent(currentEvent, event)) {
                    full.append(delta);
                    listener.onDelta(delta);
                } else if (full.length() == 0 || delta.length() > full.length()) {
                    // message.completed 等事件可能携带完整正文
                    full.setLength(0);
                    full.append(delta);
                }
            }

            if (isStreamEnd(currentEvent, event)) {
                break;
            }
        }

        if (full.length() == 0) {
            listener.onError("扣子流式响应无内容，请确认 Bot 已发布到「API」渠道且 PAT 有权限");
        } else {
            listener.onComplete(full.toString(), conversationId);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractMessageContent(Map<String, Object> event, String eventName) {
        Map<String, Object> payload = event;
        Object dataObj = event.get("data");
        if (dataObj instanceof Map) {
            payload = (Map<String, Object>) dataObj;
        }

        String content = stringifyContent(payload.get("content"));
        if (content != null && !content.isEmpty()) {
            return content;
        }

        Object msg = payload.get("message");
        if (msg == null) {
            msg = event.get("message");
        }
        if (msg instanceof Map) {
            Map<String, Object> message = (Map<String, Object>) msg;
            content = stringifyContent(message.get("content"));
            if (content != null && !content.isEmpty()) {
                return content;
            }
        }
        return null;
    }

    private String resolveEventName(String eventName, Map<String, Object> event) {
        if (eventName != null && !eventName.isEmpty()) {
            return eventName;
        }
        Object ev = event.get("event");
        return ev != null ? ev.toString() : "";
    }

    private boolean isDeltaEvent(String eventName, Map<String, Object> event) {
        String ev = resolveEventName(eventName, event);
        if (ev.contains("message.delta")) {
            return true;
        }
        Object type = event.get("type");
        if (type == null && event.get("data") instanceof Map) {
            type = ((Map<?, ?>) event.get("data")).get("type");
        }
        return "answer".equals(type) && !ev.contains("completed");
    }

    private boolean isStreamEnd(String eventName, Map<String, Object> event) {
        String ev = resolveEventName(eventName, event);
        if (ev.contains("chat.completed") || ev.contains("chat.failed") || "done".equals(ev)) {
            return true;
        }
        if (ev.contains("message.completed")) {
            return true;
        }
        return false;
    }

    private String stringifyContent(Object content) {
        if (content == null) {
            return null;
        }
        if (content instanceof String) {
            return (String) content;
        }
        if (content instanceof Map) {
            Object text = ((Map<?, ?>) content).get("text");
            if (text != null) {
                return text.toString();
            }
        }
        if (content instanceof List) {
            StringBuilder sb = new StringBuilder();
            for (Object item : (List<?>) content) {
                if (item instanceof Map) {
                    Object text = ((Map<?, ?>) item).get("text");
                    if (text != null) {
                        sb.append(text);
                    }
                }
            }
            return sb.length() > 0 ? sb.toString() : null;
        }
        return content.toString();
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        }
        return "";
    }

    private static byte[] readAllBytes(InputStream is) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[4096];
        int n;
        while ((n = is.read(data)) != -1) {
            buffer.write(data, 0, n);
        }
        return buffer.toByteArray();
    }
}
