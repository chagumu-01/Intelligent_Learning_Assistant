package com.shuxuejia.service;

import com.shuxuejia.server.JsonUtils;
import com.shuxuejia.store.AppStateStore;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 扣子对话代理：流式 SSE、后端鉴权 Token、按模块维护会话上下文。
 */
public class CozeChatHandler {
    private final CozeService coze = CozeService.getInstance();
    private final LearningAssistantService learning;
    private final AppStateStore store;

    public CozeChatHandler(LearningAssistantService learning, AppStateStore store) {
        this.learning = learning;
        this.store = store;
    }

    public Map<String, Object> config() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cozeEnabled", coze.isEnabled());
        result.put("botId", coze.getBotId());
        result.put("tokenUrl", "/api/coze/token");
        result.put("streamUrl", "/api/coze/chat/stream");
        return result;
    }

    /** 探测扣子 API 是否可用（Bot 是否已发布到 API 渠道） */
    public Map<String, Object> connectionStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cozeEnabled", coze.isEnabled());
        result.put("botId", coze.getBotId());
        if (!coze.isEnabled()) {
            result.put("ok", false);
            result.put("message", "未配置 COZE_PAT_TOKEN");
            return result;
        }
        String probe = coze.probeConnection();
        result.put("ok", probe == null);
        result.put("message", probe == null ? "扣子 API 连接正常" : probe);
        return result;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> token() throws IOException {
        if (!coze.isEnabled()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("code", 1);
            err.put("msg", "未配置 COZE_PAT_TOKEN");
            return err;
        }
        Map<String, Object> data = coze.createOAuthToken();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", 0);
        result.put("data", data);
        // Web Chat SDK 兼容字段
        Object accessToken = data.get("access_token");
        if (accessToken != null) {
            result.put("access_token", accessToken);
            result.put("expires_in", data.get("expires_in"));
        }
        return result;
    }

    public void handleStream(HttpExchange exchange, Map<String, Object> body) throws IOException {
        if (!coze.isEnabled()) {
            writeSseError(exchange, "未配置 COZE_PAT_TOKEN，请在服务端设置环境变量");
            return;
        }

        String module = text(body.get("module"), "chat");
        String userId = text(body.get("userId"), "learning_user");
        String message = buildUserMessage(module, body);
        if (message.trim().isEmpty()) {
            writeSseError(exchange, "消息内容不能为空");
            return;
        }

        String conversationId = getSessionConversationId(module);
        if (body.get("conversationId") != null && !text(body.get("conversationId"), "").isEmpty()) {
            conversationId = text(body.get("conversationId"), conversationId);
        }

        exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.getResponseHeaders().set("Connection", "keep-alive");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, 0);

        OutputStream os = exchange.getResponseBody();
        final StringBuilder fullText = new StringBuilder();
        final String[] convHolder = new String[]{conversationId};

        try {
            coze.chatStream(userId, conversationId, message, new CozeService.StreamListener() {
                @Override
                public void onConversationId(String id) {
                    convHolder[0] = id;
                    emit(os, event("conversation", id));
                }

                @Override
                public void onDelta(String text) {
                    fullText.append(text);
                    emit(os, event("delta", text));
                }

                @Override
                public void onComplete(String full, String convId) {
                    if (convId != null && !convId.isEmpty()) {
                        convHolder[0] = convId;
                        saveSessionConversationId(module, convId);
                    }
                    String content = fullText.length() > 0 ? fullText.toString() : full;
                    if (content == null || content.trim().isEmpty()) {
                        emit(os, event("error", "扣子未返回有效内容"));
                        return;
                    }
                    Map<String, Object> done = finalizeModule(module, body, content);
                    if (done.get("error") != null) {
                        emit(os, event("error", done.get("error").toString()));
                        return;
                    }
                    done.put("conversationId", convHolder[0]);
                    done.put("module", module);
                    emit(os, event("done", done));
                }

                @Override
                public void onError(String message) {
                    emit(os, event("error", message));
                }
            });
        } finally {
            try {
                os.flush();
                os.close();
            } catch (IOException ignored) {
            }
        }
    }

    private Map<String, Object> finalizeModule(String module, Map<String, Object> body, String content) {
        switch (module) {
            case "solve":
                if (Boolean.TRUE.equals(body.get("followUp"))) {
                    return learning.finalizeCozeChat(body, content);
                }
                return learning.finalizeCozeSolve(body, content);
            case "summary":
                return learning.finalizeCozeSummary(body, content);
            case "report":
                return learning.finalizeCozeReport(body, content);
            case "chat":
            default:
                return learning.finalizeCozeChat(body, content);
        }
    }

    private String buildUserMessage(String module, Map<String, Object> body) {
        switch (module) {
            case "solve":
                if (Boolean.TRUE.equals(body.get("followUp"))) {
                    return text(body.get("message"), "");
                }
                return learning.buildCozeSolvePrompt(
                        text(body.get("subject"), "数学"),
                        text(body.get("question"), text(body.get("message"), "")),
                        text(body.get("expectation"), "标准讲解"));
            case "summary":
                return learning.buildCozeSummaryPrompt(
                        text(body.get("text"), text(body.get("message"), "")),
                        text(body.get("level"), "standard"));
            case "report":
                return learning.buildCozeReportPrompt(body);
            case "chat":
            default:
                return text(body.get("message"), "");
        }
    }

    @SuppressWarnings("unchecked")
    private String getSessionConversationId(String module) {
        Map<String, Object> state = store.readState();
        Object sessions = state.get("cozeSessions");
        if (sessions instanceof Map) {
            Object id = ((Map<String, Object>) sessions).get(module);
            return id != null ? id.toString() : "";
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private void saveSessionConversationId(String module, String conversationId) {
        Map<String, Object> state = store.readState();
        Map<String, Object> sessions;
        Object existing = state.get("cozeSessions");
        if (existing instanceof Map) {
            sessions = new LinkedHashMap<>((Map<String, Object>) existing);
        } else {
            sessions = new LinkedHashMap<>();
        }
        sessions.put(module, conversationId);
        state.put("cozeSessions", sessions);
        store.writeState(state);
    }

    private void writeSseError(HttpExchange exchange, String message) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=UTF-8");
        exchange.sendResponseHeaders(200, 0);
        OutputStream os = exchange.getResponseBody();
        emit(os, event("error", message));
        os.close();
    }

    private static Map<String, Object> event(String type, Object payload) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("type", type);
        if ("delta".equals(type)) {
            e.put("content", payload);
        } else if ("conversation".equals(type)) {
            e.put("conversationId", payload);
        } else if ("done".equals(type)) {
            e.put("result", payload);
        } else if ("error".equals(type)) {
            e.put("message", payload);
        }
        return e;
    }

    private static void emit(OutputStream os, Map<String, Object> event) {
        try {
            String line = "data: " + JsonUtils.stringify(event) + "\n\n";
            os.write(line.getBytes(StandardCharsets.UTF_8));
            os.flush();
        } catch (IOException ignored) {
        }
    }

    private static String text(Object value, String fallback) {
        return value == null || value.toString().trim().isEmpty() ? fallback : value.toString().trim();
    }
}
