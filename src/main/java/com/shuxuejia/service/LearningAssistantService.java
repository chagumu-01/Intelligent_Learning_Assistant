package com.shuxuejia.service;

import com.shuxuejia.store.AppStateStore;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class LearningAssistantService {
    private final AppStateStore store;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
    private static final String API_KEY = System.getenv().getOrDefault("AI_API_KEY",
            System.getProperty("ai.api.key", ""));
    private static final String API_URL = System.getenv().getOrDefault("AI_API_URL",
            System.getProperty("ai.api.url", "https://api.deepseek.com/v1/chat/completions"));
    private static final String API_MODEL = System.getenv().getOrDefault("AI_API_MODEL",
            System.getProperty("ai.api.model", "deepseek-chat"));

    public LearningAssistantService(AppStateStore store) {
        this.store = store;
    }

    /* ---------- System ---------- */
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("alive", true);
        result.put("service", "智能学习助手");
        result.put("time", timeFormat.format(new Date()));
        boolean cozeEnabled = CozeService.getInstance().isEnabled();
        result.put("cozeEnabled", cozeEnabled);
        result.put("botId", CozeService.getInstance().getBotId());
        result.put("aiEnabled", cozeEnabled || !API_KEY.isEmpty());
        return result;
    }

    /* ---------- Dashboard ---------- */
    public Map<String, Object> dashboard() {
        Map<String, Object> state = store.readState();
        Map<String, Object> stats = stats(state);
        List<Map<String, Object>> cards = new ArrayList<>();
        cards.add(card("今日学习时长", stats.get("studyMinutes") + " 分钟", "建议保持25分钟专注块"));
        cards.add(card("累计解题", String.valueOf(toInt(stats.get("solvedCount"))) + " 次", "每一次练习都算数"));
        cards.add(card("文本摘要", String.valueOf(toInt(stats.get("summaryCount"))) + " 次", "提炼核心考点"));
        cards.add(card("错题总数", String.valueOf(toInt(stats.get("mistakeCount"))) + " 题", "从错误中生长"));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cards", cards);
        payload.put("quickActions", Arrays.asList("AI解题", "文本摘要", "错题本", "学习报告"));
        payload.put("recentActivity", recentActivity(state));
        payload.put("focusTips", Arrays.asList(
                "做题前先判断题型，明确已知条件和目标量。",
                "摘要时优先抓定义、结论、方法和例题套路。",
                "错题重做前先判断属于概念、计算还是审题问题。"
        ));
        return payload;
    }

    /* ---------- Report ---------- */
    public Map<String, Object> report() {
        Map<String, Object> state = store.readState();
        Map<String, Object> stats = stats(state);
        int solved = toInt(stats.get("solvedCount"));
        int correct = toInt(stats.get("correctCount"));
        int accuracy = solved == 0 ? 0 : correct * 100 / solved;

        Map<String, Integer> topicCounts = new LinkedHashMap<>();
        List<Map<String, Object>> mistakes = mistakes(state);
        for (Map<String, Object> item : mistakes) {
            String topic = text(item.get("knowledgePoint"), "基础概念");
            topicCounts.put(topic, topicCounts.getOrDefault(topic, 0) + 1);
        }

        List<Map<String, Object>> weaknesses = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : topicCounts.entrySet()) {
            weaknesses.add(metric(entry.getKey(), entry.getValue(), entry.getValue() >= 3 ? "高频薄弱" : "建议巩固"));
        }
        weaknesses.sort((a, b) -> toInt(b.get("value")) - toInt(a.get("value")));

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("overview", Arrays.asList(
                metric("今日学习时长", toInt(stats.get("studyMinutes")), "分钟"),
                metric("解题正确率", accuracy, "%"),
                metric("累计摘要", toInt(stats.get("summaryCount")), "次"),
                metric("错题总数", toInt(stats.get("mistakeCount")), "题")
        ));
        report.put("weaknesses", weaknesses.isEmpty()
                ? Arrays.asList(metric("暂无明显薄弱点", 0, "继续保持"))
                : weaknesses.subList(0, Math.min(5, weaknesses.size())));
        report.put("recommendations", buildRecommendations(weaknesses));
        report.put("masteryMap", buildMasteryMap(mistakes));
        report.put("heatmapData", buildHeatmapData(mistakes));
        return report;
    }

    /* ---------- History ---------- */
    public Map<String, Object> history() {
        Map<String, Object> state = store.readState();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("solveHistory", list(state, "solveHistory"));
        payload.put("summaryHistory", list(state, "summaryHistory"));
        payload.put("plans", list(state, "plans"));
        return payload;
    }

    /* ---------- Profile ---------- */
    public Map<String, Object> getProfile() {
        return (Map<String, Object>) store.readState().get("profile");
    }

    public Map<String, Object> saveProfile(Map<String, Object> request) {
        Map<String, Object> state = store.readState();
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("name", text(request.get("name"), "学习者"));
        profile.put("grade", text(request.get("grade"), "高一"));
        profile.put("goal", text(request.get("goal"), "稳步提升数理化理解与解题能力"));
        profile.put("targetExamDate", text(request.get("targetExamDate"), ""));
        profile.put("bio", text(request.get("bio"), "先从今天的一道题开始。"));
        profile.put("darkMode", Boolean.TRUE.equals(request.get("darkMode")));
        profile.put("eyeCareMode", request.get("eyeCareMode") == null || Boolean.TRUE.equals(request.get("eyeCareMode")));
        state.put("profile", profile);
        store.writeState(state);
        return profile;
    }

    /* ---------- AI Solve ---------- */
    @SuppressWarnings("unchecked")
    public Map<String, Object> solve(Map<String, Object> request) {
        String subject = text(request.get("subject"), "数学");
        String question = text(request.get("question"), "");
        String expectation = text(request.get("expectation"), "标准讲解");

        if (question.trim().isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "请输入题目内容");
            return err;
        }

        Map<String, Object> result;
        if (CozeService.getInstance().isEnabled()) {
            result = cozeSolveSync(subject, question, expectation);
        } else if (!API_KEY.isEmpty()) {
            result = aiSolve(subject, question, expectation);
        } else {
            result = ruleSolve(subject, question, expectation);
        }

        result.put("id", UUID.randomUUID().toString());
        result.put("subject", subject);
        result.put("question", question);
        result.put("expectation", expectation);
        result.put("createdAt", timeFormat.format(new Date()));

        boolean isCorrect = Boolean.TRUE.equals(request.get("isCorrect"));
        boolean addMistake = Boolean.TRUE.equals(request.get("addMistake"));

        Map<String, Object> state = store.readState();
        prependRecord(list(state, "solveHistory"), result);
        incrementStats(state, "solvedCount", 1);
        incrementStats(state, "studyMinutes", 12);
        if (isCorrect) incrementStats(state, "correctCount", 1);
        if (addMistake || !isCorrect) {
            Map<String, Object> mistake = new LinkedHashMap<>();
            mistake.put("id", UUID.randomUUID().toString());
            mistake.put("subject", subject);
            mistake.put("question", question);
            mistake.put("analysis", text(result.get("answer"), ""));
            mistake.put("knowledgePoint", text(result.get("knowledgePoint"), subject + "基础概念"));
            mistake.put("reason", isCorrect ? "需要进一步巩固" : "答错题目");
            mistake.put("source", "AI解题");
            mistake.put("createdAt", timeFormat.format(new Date()));
            prependRecord(list(state, "mistakes"), mistake);
            refreshMistakeCount(stats(state), list(state, "mistakes").size());
        }
        store.writeState(state);
        return result;
    }

    /* ---------- Text Summary ---------- */
    public Map<String, Object> summarize(Map<String, Object> request) {
        String text = text(request.get("text"), "");
        String level = text(request.get("level"), "standard");
        String sourceType = text(request.get("sourceType"), "text");

        Map<String, Object> result;
        if (text.trim().isEmpty()) {
            result = emptySummary();
        } else if (CozeService.getInstance().isEnabled()) {
            result = cozeSummarizeSync(text, level);
        } else if (!API_KEY.isEmpty()) {
            result = aiSummarize(text, level);
        } else {
            result = ruleSummarize(text, level);
        }

        result.put("id", UUID.randomUUID().toString());
        result.put("sourceType", sourceType);
        result.put("level", level);
        result.put("createdAt", timeFormat.format(new Date()));

        Map<String, Object> state = store.readState();
        prependRecord(list(state, "summaryHistory"), result);
        incrementStats(state, "summaryCount", 1);
        incrementStats(state, "studyMinutes", 8);
        store.writeState(state);
        return result;
    }

    /* ---------- Learning Plan ---------- */
    public Map<String, Object> generatePlan(Map<String, Object> request) {
        String goal = text(request.get("goal"), "巩固基础并提升做题稳定性");
        String weakPoint = text(request.get("weakPoint"), "全部知识点");
        int days = Math.max(3, toInt(request.get("days")) == 0 ? 7 : toInt(request.get("days")));

        List<Map<String, Object>> tasks = new ArrayList<>();
        for (int i = 1; i <= days; i++) {
            String focus = i % 3 == 1 ? "概念梳理" : (i % 3 == 2 ? "例题拆解" : "错题复盘");
            tasks.add(planTask("第 " + i + " 天", focus, weakPoint, goal));
        }

        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("id", UUID.randomUUID().toString());
        plan.put("goal", goal);
        plan.put("weakPoint", weakPoint);
        plan.put("days", days);
        plan.put("tasks", tasks);
        plan.put("createdAt", timeFormat.format(new Date()));
        plan.put("schedules", generateDailySchedule(tasks));

        Map<String, Object> state = store.readState();
        prependRecord(list(state, "plans"), plan);
        store.writeState(state);
        return plan;
    }

    /* ---------- Mistakes CRUD ---------- */
    public Map<String, Object> listMistakes() {
        Map<String, Object> state = store.readState();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("items", list(state, "mistakes"));
        payload.put("total", list(state, "mistakes").size());
        return payload;
    }

    public Map<String, Object> saveMistake(Map<String, Object> request) {
        Map<String, Object> state = store.readState();
        Map<String, Object> mistake = new LinkedHashMap<>();
        mistake.put("id", UUID.randomUUID().toString());
        mistake.put("subject", text(request.get("subject"), "数学"));
        mistake.put("question", text(request.get("question"), ""));
        mistake.put("analysis", text(request.get("analysis"), ""));
        mistake.put("knowledgePoint", text(request.get("knowledgePoint"), "基础概念"));
        mistake.put("reason", text(request.get("reason"), "待复盘"));
        mistake.put("source", text(request.get("source"), "手动录入"));
        mistake.put("createdAt", timeFormat.format(new Date()));
        prependRecord(list(state, "mistakes"), mistake);
        refreshMistakeCount(stats(state), list(state, "mistakes").size());
        incrementStats(state, "studyMinutes", 5);
        store.writeState(state);
        return mistake;
    }

    public Map<String, Object> deleteMistake(String id) {
        Map<String, Object> state = store.readState();
        List<Map<String, Object>> mistakes = list(state, "mistakes");
        boolean found = mistakes.removeIf(item -> id.equals(item.get("id")));
        state.put("mistakes", new ArrayList<>(mistakes));
        refreshMistakeCount(stats(state), mistakes.size());
        store.writeState(state);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deleted", found);
        result.put("remaining", mistakes.size());
        return result;
    }

    /* ---------- Reset ---------- */
    public Map<String, Object> resetRecords() {
        Map<String, Object> state = store.readState();
        state.put("mistakes", new ArrayList<>());
        state.put("solveHistory", new ArrayList<>());
        state.put("summaryHistory", new ArrayList<>());
        state.put("plans", new ArrayList<>());
        state.put("chatHistory", new ArrayList<>());
        Map<String, Object> st = stats(state);
        st.put("studyMinutes", 0);
        st.put("solvedCount", 0);
        st.put("summaryCount", 0);
        st.put("mistakeCount", 0);
        st.put("correctCount", 0);
        store.writeState(state);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reset", true);
        result.put("message", "学习记录已清空");
        return result;
    }

    /* ---------- AI Chat ---------- */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chat(Map<String, Object> request) {
        String message = text(request.get("message"), "");
        if (message.trim().isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "请输入问题");
            return err;
        }

        Map<String, Object> state = store.readState();
        List<Map<String, Object>> chatHistory = list(state, "chatHistory");

        String reply;
        if (CozeService.getInstance().isEnabled()) {
            reply = cozeChatSync(message, "chat");
        } else if (!API_KEY.isEmpty()) {
            reply = aiChat(message, chatHistory);
        } else {
            reply = ruleChat(message);
        }

        Map<String, Object> userMsg = new LinkedHashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", message);
        userMsg.put("time", timeFormat.format(new Date()));
        chatHistory.add(userMsg);

        Map<String, Object> assistantMsg = new LinkedHashMap<>();
        assistantMsg.put("role", "assistant");
        assistantMsg.put("content", reply);
        assistantMsg.put("time", timeFormat.format(new Date()));
        chatHistory.add(assistantMsg);

        if (chatHistory.size() > 50) {
            chatHistory.subList(0, chatHistory.size() - 50).clear();
        }

        incrementStats(state, "studyMinutes", 5);
        store.writeState(state);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reply", reply);
        result.put("history", new ArrayList<>(chatHistory));
        return result;
    }

    public Map<String, Object> getChatHistory() {
        Map<String, Object> state = store.readState();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("history", list(state, "chatHistory"));
        return result;
    }

    /* ---------- Mind Map ---------- */
    @SuppressWarnings("unchecked")
    public Map<String, Object> generateMindMap(Map<String, Object> request) {
        String topic = text(request.get("topic"), "");
        if (topic.trim().isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "请输入知识点主题");
            return err;
        }
        Map<String, Object> mindMap = buildMindMapTree(topic);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", topic);
        result.put("mindMap", mindMap);
        return result;
    }

    /* ==============================
     * Coze Integration (stream finalize + prompts)
     * ============================== */

    public String buildCozeSolvePrompt(String subject, String question, String expectation) {
        return buildSolvePrompt(subject, question, expectation);
    }

    public String buildCozeSummaryPrompt(String text, String level) {
        return buildSummaryPrompt(text, level);
    }

    @SuppressWarnings("unchecked")
    public String buildCozeReportPrompt(Map<String, Object> body) {
        Map<String, Object> state = store.readState();
        Map<String, Object> stats = stats(state);
        List<Map<String, Object>> mistakes = mistakes(state);
        StringBuilder sb = new StringBuilder();
        sb.append("你是一位学习规划师。请根据以下学习数据，生成一份「AI学习分析报告」，包含：\n");
        sb.append("1. 整体学习状态评价\n");
        sb.append("2. 薄弱知识点分析与原因\n");
        sb.append("3. 未来一周可执行的学习建议（3-5条）\n");
        sb.append("4. 鼓励性结语\n\n");
        sb.append("数据：今日学习").append(stats.get("studyMinutes")).append("分钟；");
        sb.append("累计解题").append(stats.get("solvedCount")).append("次；");
        sb.append("摘要").append(stats.get("summaryCount")).append("次；");
        sb.append("错题").append(stats.get("mistakeCount")).append("题。\n");
        if (!mistakes.isEmpty()) {
            sb.append("近期错题知识点：");
            int limit = Math.min(5, mistakes.size());
            for (int i = 0; i < limit; i++) {
                sb.append(mistakes.get(i).get("knowledgePoint")).append("、");
            }
            sb.append("\n");
        }
        String extra = text(body.get("message"), "");
        if (!extra.isEmpty()) {
            sb.append("补充说明：").append(extra).append("\n");
        }
        return sb.toString();
    }

    public Map<String, Object> finalizeCozeSolve(Map<String, Object> request, String content) {
        if (content == null || content.trim().isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "扣子未返回解题内容");
            return err;
        }
        String subject = text(request.get("subject"), "数学");
        String question = text(request.get("question"), text(request.get("message"), ""));
        String expectation = text(request.get("expectation"), "标准讲解");
        Map<String, Object> result = parseAIResponse(content, subject, question);
        if (result.get("answer").toString().isEmpty()) {
            result.put("answer", content.trim());
        }
        result.put("id", UUID.randomUUID().toString());
        result.put("subject", subject);
        result.put("question", question);
        result.put("expectation", expectation);
        result.put("createdAt", timeFormat.format(new Date()));
        result.put("rawContent", content);

        Map<String, Object> state = store.readState();
        prependRecord(list(state, "solveHistory"), result);
        incrementStats(state, "solvedCount", 1);
        incrementStats(state, "studyMinutes", 12);
        boolean isCorrect = Boolean.TRUE.equals(request.get("isCorrect"));
        boolean addMistake = Boolean.TRUE.equals(request.get("addMistake"));
        if (isCorrect) incrementStats(state, "correctCount", 1);
        if (addMistake || !isCorrect) {
            Map<String, Object> mistake = new LinkedHashMap<>();
            mistake.put("id", UUID.randomUUID().toString());
            mistake.put("subject", subject);
            mistake.put("question", question);
            mistake.put("analysis", text(result.get("answer"), ""));
            mistake.put("knowledgePoint", text(result.get("knowledgePoint"), subject + "基础概念"));
            mistake.put("reason", isCorrect ? "需要进一步巩固" : "答错题目");
            mistake.put("source", "AI解题");
            mistake.put("createdAt", timeFormat.format(new Date()));
            prependRecord(list(state, "mistakes"), mistake);
            refreshMistakeCount(stats(state), list(state, "mistakes").size());
        }
        store.writeState(state);
        return result;
    }

    public Map<String, Object> finalizeCozeSummary(Map<String, Object> request, String content) {
        if (content == null || content.trim().isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "扣子未返回摘要内容");
            return err;
        }
        String level = text(request.get("level"), "standard");
        String sourceType = text(request.get("sourceType"), "text");
        Map<String, Object> result = parseSummaryResponse(content, level);
        if (result.get("standard").toString().isEmpty() && !content.isEmpty()) {
            result.put("standard", content);
            result.put(level, content);
        }
        result.put("id", UUID.randomUUID().toString());
        result.put("sourceType", sourceType);
        result.put("level", level);
        result.put("createdAt", timeFormat.format(new Date()));
        result.put("rawContent", content);

        Map<String, Object> state = store.readState();
        prependRecord(list(state, "summaryHistory"), result);
        incrementStats(state, "summaryCount", 1);
        incrementStats(state, "studyMinutes", 8);
        store.writeState(state);
        return result;
    }

    public Map<String, Object> finalizeCozeReport(Map<String, Object> request, String content) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("analysis", content);
        result.put("createdAt", timeFormat.format(new Date()));
        Map<String, Object> state = store.readState();
        state.put("lastReportAnalysis", result);
        incrementStats(state, "studyMinutes", 5);
        store.writeState(state);
        return result;
    }

    public Map<String, Object> finalizeCozeChat(Map<String, Object> request, String content) {
        String message = text(request.get("message"), "");
        Map<String, Object> state = store.readState();
        List<Map<String, Object>> chatHistory = list(state, "chatHistory");

        Map<String, Object> userMsg = new LinkedHashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", message);
        userMsg.put("time", timeFormat.format(new Date()));
        chatHistory.add(userMsg);

        Map<String, Object> assistantMsg = new LinkedHashMap<>();
        assistantMsg.put("role", "assistant");
        assistantMsg.put("content", content);
        assistantMsg.put("time", timeFormat.format(new Date()));
        chatHistory.add(assistantMsg);

        if (chatHistory.size() > 50) {
            chatHistory.subList(0, chatHistory.size() - 50).clear();
        }
        incrementStats(state, "studyMinutes", 5);
        store.writeState(state);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reply", content);
        result.put("history", new ArrayList<>(chatHistory));
        return result;
    }

    public Map<String, Object> getLastReportAnalysis() {
        Map<String, Object> state = store.readState();
        Object last = state.get("lastReportAnalysis");
        if (last instanceof Map) {
            return (Map<String, Object>) last;
        }
        return new LinkedHashMap<>();
    }

    private Map<String, Object> cozeSolveSync(String subject, String question, String expectation) {
        String response = cozeChatSync(buildSolvePrompt(subject, question, expectation), "solve");
        return parseAIResponse(response, subject, question);
    }

    private Map<String, Object> cozeSummarizeSync(String text, String level) {
        String response = cozeChatSync(buildSummaryPrompt(text, level), "summary");
        Map<String, Object> result = parseSummaryResponse(response, level);
        if (result.get("standard").toString().isEmpty()) {
            result.put("standard", response);
            result.put(level, response);
        }
        return result;
    }

    private String cozeChatSync(String message, String module) {
        final StringBuilder full = new StringBuilder();
        final String[] error = new String[]{null};
        CozeService.getInstance().chatStream("learning_user", getCozeSessionId(module), message,
                new CozeService.StreamListener() {
                    @Override
                    public void onConversationId(String conversationId) {
                        saveCozeSessionId(module, conversationId);
                    }

                    @Override
                    public void onDelta(String text) {
                        full.append(text);
                    }

                    @Override
                    public void onComplete(String fullText, String conversationId) {
                        if (conversationId != null) {
                            saveCozeSessionId(module, conversationId);
                        }
                        if (full.length() == 0 && fullText != null) {
                            full.append(fullText);
                        }
                    }

                    @Override
                    public void onError(String errMsg) {
                        error[0] = errMsg;
                    }
                });
        if (error[0] != null) {
            return "扣子 AI 暂时不可用：" + error[0] + "。请检查服务端 COZE_PAT_TOKEN 配置。";
        }
        return full.length() > 0 ? full.toString() : "AI 暂无回复，请稍后重试。";
    }

    @SuppressWarnings("unchecked")
    private String getCozeSessionId(String module) {
        Map<String, Object> state = store.readState();
        Object sessions = state.get("cozeSessions");
        if (sessions instanceof Map) {
            Object id = ((Map<String, Object>) sessions).get(module);
            return id != null ? id.toString() : "";
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private void saveCozeSessionId(String module, String conversationId) {
        if (conversationId == null || conversationId.isEmpty()) return;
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

    /* ==============================
     * AI API Methods
     * ============================== */

    private Map<String, Object> aiSolve(String subject, String question, String expectation) {
        String prompt = buildSolvePrompt(subject, question, expectation);
        String response = callAI(prompt);
        return parseAIResponse(response, subject, question);
    }

    private String aiChat(String message, List<Map<String, Object>> history) {
        return callAIChat(message, history);
    }

    private Map<String, Object> aiSummarize(String text, String level) {
        String prompt = buildSummaryPrompt(text, level);
        String response = callAI(prompt);
        return parseSummaryResponse(response, level);
    }

    private String callAI(String systemPrompt) {
        try {
            URL url = new URL(API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + API_KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", API_MODEL);
            body.put("temperature", 0.7);
            body.put("max_tokens", 2048);

            List<Map<String, Object>> messages = new ArrayList<>();
            Map<String, Object> sysMsg = new LinkedHashMap<>();
            sysMsg.put("role", "system");
            sysMsg.put("content", systemPrompt);
            messages.add(sysMsg);
            body.put("messages", messages);

            String jsonBody = com.shuxuejia.server.JsonUtils.stringify(body);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (is == null) return "AI服务暂时不可用，请稍后重试。";
            String respBody = new String(readAllBytes(is), StandardCharsets.UTF_8);

            if (code != 200) return "AI接口返回错误(" + code + ")，请检查API配置。";

            Object parsed = com.shuxuejia.server.JsonUtils.parse(respBody);
            if (parsed instanceof Map) {
                Map<?, ?> respMap = (Map<?, ?>) parsed;
                Object choices = respMap.get("choices");
                if (choices instanceof List && !((List<?>) choices).isEmpty()) {
                    Object first = ((List<?>) choices).get(0);
                    if (first instanceof Map) {
                        Object msg = ((Map<?, ?>) first).get("message");
                        if (msg instanceof Map) {
                            Object content = ((Map<?, ?>) msg).get("content");
                            return content != null ? content.toString() : "AI返回了空内容。";
                        }
                    }
                }
            }
            return "AI响应解析失败，请重试。";
        } catch (Exception e) {
            return "AI服务连接失败：" + e.getMessage() + "。将使用本地规则引擎。";
        }
    }

    private String callAIChat(String message, List<Map<String, Object>> history) {
        try {
            URL url = new URL(API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + API_KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", API_MODEL);
            body.put("temperature", 0.7);
            body.put("max_tokens", 2048);

            List<Map<String, Object>> messages = new ArrayList<>();
            Map<String, Object> sysMsg = new LinkedHashMap<>();
            sysMsg.put("role", "system");
            sysMsg.put("content", "你是一位经验丰富的AI学习辅导老师，擅长用通俗易懂的方式讲解数理化知识。你可以多轮对话，根据学生的追问深入解答。鼓励学生思考，引导而非直接给答案。");
            messages.add(sysMsg);

            int recentStart = Math.max(0, history.size() - 10);
            for (int i = recentStart; i < history.size(); i++) {
                Map<String, Object> h = history.get(i);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("role", h.get("role"));
                m.put("content", h.get("content"));
                messages.add(m);
            }
            Map<String, Object> userMsg = new LinkedHashMap<>();
            userMsg.put("role", "user");
            userMsg.put("content", message);
            messages.add(userMsg);

            body.put("messages", messages);

            String jsonBody = com.shuxuejia.server.JsonUtils.stringify(body);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (is == null) return "AI服务暂时不可用。";
            String respBody = new String(readAllBytes(is), StandardCharsets.UTF_8);

            Object parsed = com.shuxuejia.server.JsonUtils.parse(respBody);
            if (parsed instanceof Map) {
                Map<?, ?> respMap = (Map<?, ?>) parsed;
                Object choices = respMap.get("choices");
                if (choices instanceof List && !((List<?>) choices).isEmpty()) {
                    Object first = ((List<?>) choices).get(0);
                    if (first instanceof Map) {
                        Object msg = ((Map<?, ?>) first).get("message");
                        if (msg instanceof Map) {
                            Object content = ((Map<?, ?>) msg).get("content");
                            return content != null ? content.toString() : "AI返回了空内容。";
                        }
                    }
                }
            }
            return "AI响应解析失败。";
        } catch (Exception e) {
            return ruleChat(message);
        }
    }

    private byte[] readAllBytes(InputStream is) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[4096];
        int n;
        while ((n = is.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, n);
        }
        return buffer.toByteArray();
    }

    /* ==============================
     * AI Prompt Builders
     * ============================== */

    private String buildSolvePrompt(String subject, String question, String expectation) {
        return "你是一位资深" + subject + "辅导老师。请按以下格式回答题目：\n" +
               "【知识点】标注本题考查的核心知识点\n" +
               "【答案】给出最终答案\n" +
               "【分步解析】列出详细解题步骤（每个步骤用数字标注）\n" +
               "【易错提醒】指出本题常见的错误和陷阱\n" +
               "【举一反三】给出1-2个同类变式题或思路拓展\n" +
               "【鼓励】用一句话鼓励学生\n\n" +
               "讲解风格：" + expectation + "\n" +
               "学科：" + subject + "\n" +
               "题目：" + question;
    }

    private String buildSummaryPrompt(String text, String level) {
        String lengthDesc = "标准".equals(level) ? "中等篇幅(200-400字)" :
                            "详细".equals(level) ? "详细篇幅(400-800字)" : "精简篇幅(80-150字)";
        return "请对以下文本进行智能摘要，要求：\n" +
               "1. 摘要长度：" + lengthDesc + "\n" +
               "2. 提取3-5个关键要点\n" +
               "3. 保留核心概念、重要结论和关键数据\n" +
               "4. 用清晰的中文表达\n\n" +
               "输出格式：\n" +
               "【标题】给这段内容起一个标题\n" +
               "【摘要】\n" +
               "【关键要点】每点一行，用-开头\n\n" +
               "原文：\n" + text;
    }

    /* ==============================
     * AI Response Parsers
     * ============================== */

    private Map<String, Object> parseAIResponse(String response, String subject, String question) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answer", extractSection(response, "【答案】", ""));
        result.put("knowledgePoint", extractSection(response, "【知识点】", subject + "基础概念"));
        result.put("steps", extractList(response, "【分步解析】"));
        result.put("pitfalls", extractList(response, "【易错提醒】"));
        result.put("similarTraining", extractList(response, "【举一反三】"));
        result.put("encouragement", extractSection(response, "【鼓励】", "继续加油，每一步都是进步！"));
        if (result.get("answer").toString().isEmpty() && !response.isEmpty()) {
            result.put("answer", response.substring(0, Math.min(response.length(), 500)));
        }
        return result;
    }

    private Map<String, Object> parseSummaryResponse(String response, String level) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", extractSection(response, "【标题】", "学习摘要"));
        result.put("simple", "");
        result.put("standard", "");
        result.put("detailed", "");
        String summary = extractSection(response, "【摘要】", response);
        result.put(level, summary);
        result.put("keyPoints", extractList(response, "【关键要点】"));
        return result;
    }

    private String extractSection(String text, String marker, String fallback) {
        int start = text.indexOf(marker);
        if (start < 0) return fallback;
        int contentStart = start + marker.length();
        String remaining = text.substring(contentStart);
        // Find next Chinese bracket marker
        int end = remaining.length();
        String[] markers = {"【知识点】","【答案】","【分步解析】","【易错提醒】","【举一反三】","【鼓励】","【摘要】","【关键要点】","【标题】"};
        for (String m : markers) {
            int pos = remaining.indexOf(m);
            if (pos > 0 && pos < end) end = pos;
        }
        return remaining.substring(0, end).trim();
    }

    private List<String> extractList(String text, String marker) {
        int start = text.indexOf(marker);
        if (start < 0) return Arrays.asList("请参考上方解析。");
        int contentStart = start + marker.length();
        String remaining = text.substring(contentStart);
        int end = remaining.length();
        String[] markers = {"【知识点】","【答案】","【分步解析】","【易错提醒】","【举一反三】","【鼓励】","【摘要】","【关键要点】","【标题】"};
        for (String m : markers) {
            int pos = remaining.indexOf(m);
            if (pos > 0 && pos < end) end = pos;
        }
        String section = remaining.substring(0, end).trim();
        List<String> items = new ArrayList<>();
        for (String line : section.split("\n")) {
            String trimmed = line.replaceAll("^[\\d一二三四五六七八九十]+[.、．]?\\s*", "").replaceAll("^-\\s*", "").trim();
            if (!trimmed.isEmpty()) items.add(trimmed);
        }
        return items.isEmpty() ? Arrays.asList("请参考上方解析。") : items;
    }

    /* ==============================
     * Rule-based Fallback Methods
     * ============================== */

    private Map<String, Object> ruleSolve(String subject, String question, String expectation) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("knowledgePoint", inferKnowledgePoint(subject, question));
        result.put("answer", inferAnswer(subject, question, expectation));
        result.put("steps", Arrays.asList(
                "1. 先判断题目考查模型，明确已知条件和目标量。",
                "2. 把文字条件转换成公式、关系式或关键结论。",
                "3. 按顺序推导并检查单位、符号、边界条件。",
                "4. 回到题目语境验证答案，总结快速识别方法。"
        ));
        result.put("pitfalls", Arrays.asList(
                "不要直接套公式，先确认公式适用条件。",
                "注意隐藏条件，把限制关系单独写出来。",
                "步骤不要跳太快，尤其计算符号和单位换算。"
        ));
        result.put("similarTraining", Arrays.asList(
                "把条件换成更简单的数字，先验证思路。",
                "试着只看题干，一句话总结核心考点。",
                "找一道同类题，练习先判断题型再动笔。"
        ));
        result.put("encouragement", "先理解为什么这样做，再去记步骤，效果会更稳。");
        return result;
    }

    private Map<String, Object> ruleSummarize(String text, String level) {
        List<String> sentences = splitSentences(text);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", "学习摘要");
        result.put("simple", joinSentences(sentences, Math.min(2, sentences.size())));
        result.put("standard", joinSentences(sentences, Math.min(4, sentences.size())));
        result.put("detailed", buildDetailedSummary(sentences));
        result.put("keyPoints", extractKeyPoints(sentences));
        return result;
    }

    private String ruleChat(String message) {
        String lower = message.toLowerCase();
        if (lower.contains("怎么学") || lower.contains("如何学")) {
            return "学习建议：1) 先建立知识框架，了解章节脉络；2) 通过例题理解概念应用；3) 独立完成练习并及时复盘错题。你目前主要想提升哪个学科呢？";
        }
        if (lower.contains("函数") || lower.contains("方程")) {
            return "函数与方程的核心是理解变量之间的关系。建议先从一次函数入手，掌握图像与解析式的关系，再逐步过渡到二次函数。你遇到的具体题目是什么？";
        }
        if (lower.contains("力") || lower.contains("运动")) {
            return "力学问题的关键是受力分析。记住步骤：1) 确定研究对象；2) 画出所有力（重力、弹力、摩擦力）；3) 选坐标系分解；4) 列方程求解。需要我展开讲哪一步？";
        }
        if (lower.contains("化学") || lower.contains("反应")) {
            return "化学学习要注重理解和记忆的结合。方程式不能死记，要理解反应本质（电子转移、离子结合等）。建议用思维导图梳理各章节反应类型。你想了解哪类反应？";
        }
        return "我是你的AI学习助手！你可以问我任何学习相关的问题，比如：\n- 某道题怎么做\n- 某个知识点怎么理解\n- 学习方法建议\n- 考试技巧\n请告诉我你遇到了什么困难？";
    }

    private Map<String, Object> emptySummary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", "请输入文本");
        result.put("simple", "请在上方粘贴需要总结的内容。");
        result.put("standard", "请在上方粘贴需要总结的内容。");
        result.put("detailed", "请在上方粘贴需要总结的内容，我会帮你提炼重点。");
        result.put("keyPoints", Arrays.asList("请在输入框中粘贴文本"));
        return result;
    }

    /* ==============================
     * Mind Map Builder
     * ============================== */

    private Map<String, Object> buildMindMapTree(String topic) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", topic);
        List<Map<String, Object>> children = new ArrayList<>();

        // Add branch nodes based on topic keywords
        Map<String, String[]> topicStructure = new LinkedHashMap<>();
        topicStructure.put("函数", new String[]{"一次函数(y=kx+b)", "二次函数(y=ax²+bx+c)", "反比例函数(y=k/x)", "指数与对数函数", "三角函数基础"});
        topicStructure.put("方程", new String[]{"一元一次方程", "一元二次方程", "方程组与不等式", "根的判别式", "韦达定理"});
        topicStructure.put("力学", new String[]{"牛顿三大定律", "力的合成与分解", "摩擦力分析", "万有引力", "动量与冲量"});
        topicStructure.put("电学", new String[]{"欧姆定律", "串并联电路", "电功率与焦耳定律", "电磁感应", "电场基础"});
        topicStructure.put("化学", new String[]{"物质的量", "氧化还原反应", "酸碱中和", "元素周期律", "化学键与分子结构"});

        boolean matched = false;
        for (Map.Entry<String, String[]> entry : topicStructure.entrySet()) {
            if (topic.contains(entry.getKey())) {
                matched = true;
                for (String child : entry.getValue()) {
                    Map<String, Object> childNode = new LinkedHashMap<>();
                    childNode.put("name", child);
                    List<Map<String, Object>> subChildren = new ArrayList<>();
                    for (String concept : new String[]{"定义与公式", "典型例题", "常见误区"}) {
                        Map<String, Object> subNode = new LinkedHashMap<>();
                        subNode.put("name", concept);
                        subChildren.add(subNode);
                    }
                    childNode.put("children", subChildren);
                    children.add(childNode);
                }
                break;
            }
        }

        if (!matched) {
            for (String branch : new String[]{"基本概念与定义", "核心公式与定理", "典型应用场景", "常见错误与辨析", "与其他知识点的联系"}) {
                Map<String, Object> child = new LinkedHashMap<>();
                child.put("name", branch);
                children.add(child);
            }
        }

        root.put("children", children);
        return root;
    }

    /* ==============================
     * Report Helpers
     * ============================== */

    private List<Map<String, Object>> buildHeatmapData(List<Map<String, Object>> mistakes) {
        Map<String, Map<String, Integer>> matrix = new LinkedHashMap<>();
        String[] subjects = {"数学", "物理", "化学"};
        for (String subj : subjects) {
            matrix.put(subj, new LinkedHashMap<>());
        }
        for (Map<String, Object> item : mistakes) {
            String subj = text(item.get("subject"), "数学");
            String topic = text(item.get("knowledgePoint"), "基础概念");
            Map<String, Integer> topicMap = matrix.getOrDefault(subj, new LinkedHashMap<>());
            topicMap.put(topic, topicMap.getOrDefault(topic, 0) + 1);
            matrix.put(subj, topicMap);
        }
        List<Map<String, Object>> heatmap = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> entry : matrix.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("subject", entry.getKey());
            List<Map<String, Object>> topics = new ArrayList<>();
            for (Map.Entry<String, Integer> t : entry.getValue().entrySet()) {
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("topic", t.getKey());
                cell.put("count", t.getValue());
                topics.add(cell);
            }
            row.put("topics", topics);
            heatmap.add(row);
        }
        return heatmap;
    }

    private List<Map<String, Object>> buildMasteryMap(List<Map<String, Object>> mistakes) {
        Map<String, Integer> countBySubject = new LinkedHashMap<>();
        countBySubject.put("数学", 0);
        countBySubject.put("物理", 0);
        countBySubject.put("化学", 0);
        for (Map<String, Object> item : mistakes) {
            String subject = text(item.get("subject"), "数学");
            countBySubject.put(subject, countBySubject.getOrDefault(subject, 0) + 1);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : countBySubject.entrySet()) {
            int score = Math.max(40, 92 - entry.getValue() * 12);
            list.add(metric(entry.getKey(), score, "掌握度"));
        }
        return list;
    }

    private List<Map<String, Object>> buildRecommendations(List<Map<String, Object>> weaknesses) {
        if (weaknesses.isEmpty()) {
            return Arrays.asList(
                    recommendation("保持学习节奏", "继续按25分钟学习+5分钟复盘的方式推进。"),
                    recommendation("加入预习环节", "提前浏览下一章节概念，建立前置理解。")
            );
        }
        String weakTop = text(weaknesses.get(0).get("label"), "基础概念");
        return Arrays.asList(
                recommendation("优先补弱", "围绕「" + weakTop + "」先做概念梳理，再做3题同类练习。"),
                recommendation("复盘错因", "把近期错题重新按概念、计算、审题三类归类。"),
                recommendation("先学后练", "每次先看10分钟知识点总结，再用题目验证理解。")
        );
    }

    private List<Map<String, Object>> generateDailySchedule(List<Map<String, Object>> tasks) {
        List<Map<String, Object>> schedule = new ArrayList<>();
        for (Map<String, Object> task : tasks) {
            Map<String, Object> dayPlan = new LinkedHashMap<>();
            dayPlan.put("day", task.get("day"));
            dayPlan.put("sessions", Arrays.asList(
                    createSession("08:00-08:25", "概念学习与笔记整理", task.get("focus")),
                    createSession("10:00-10:25", "例题精练", task.get("focus")),
                    createSession("14:00-14:25", "错题复盘", task.get("focus")),
                    createSession("16:00-16:25", "自测检验", task.get("focus")),
                    createSession("20:00-20:25", "日总结与明日规划", task.get("focus"))
            ));
            schedule.add(dayPlan);
        }
        return schedule;
    }

    private Map<String, Object> createSession(String time, String title, Object focus) {
        Map<String, Object> session = new LinkedHashMap<>();
        session.put("time", time);
        session.put("title", title);
        session.put("focus", focus);
        return session;
    }

    /* ==============================
     * Legacy Rule-Based Helpers
     * ============================== */

    private String inferKnowledgePoint(String subject, String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        if (lower.contains("函数") || lower.contains("f(") || lower.contains("y=")) return "函数与方程";
        if (lower.contains("方程") || lower.contains("=0") || lower.contains("解")) return "方程求解";
        if (lower.contains("力") || lower.contains("速度") || lower.contains("加速度") || lower.contains("牛顿")) return "牛顿定律";
        if (lower.contains("电") || lower.contains("电压") || lower.contains("电流") || lower.contains("电阻")) return "电路分析";
        if (lower.contains("酸") || lower.contains("碱") || lower.contains("盐") || lower.contains("离子")) return "酸碱盐反应";
        if (lower.contains("氧化") || lower.contains("还原")) return "氧化还原反应";
        if (lower.contains("三角") || lower.contains("sin") || lower.contains("cos")) return "三角函数";
        if (lower.contains("几何") || lower.contains("三角形") || lower.contains("圆")) return "几何图形";
        if (lower.contains("概率") || lower.contains("统计")) return "概率统计";
        if (lower.contains("分子") || lower.contains("原子") || lower.contains("元素")) return "物质结构";
        return subject + "基础概念";
    }

    private String inferAnswer(String subject, String question, String expectation) {
        if (question.trim().isEmpty()) return "请先输入题目内容。";
        String kp = inferKnowledgePoint(subject, question);
        if ("考前速通版".equals(expectation)) {
            return "这道" + subject + "题考查「" + kp + "」。快速解答思路：1)明确已知条件 2)选用对应公式/定理 3)代入计算 4)检查单位与结论。核心公式和完整步骤请参考下方解析。";
        }
        if ("一步一步带做".equals(expectation)) {
            return "我们先不急着要答案。第一步：把题目条件列清楚；第二步：判断属于「" + kp + "」范畴；第三步：选择对应模型逐步代入推导。这样你下次就能独立做出来。具体步骤见下方。";
        }
        return "这道题考查「" + kp + "」。建议先锁定已知条件和目标量，再用对应模型推导。下方的分步解析会帮你理清思路。";
    }

    private List<String> splitSentences(String text) {
        if (text == null || text.trim().isEmpty())
            return Arrays.asList("请粘贴需要总结的文本。");
        String[] raw = text.split("[。！？!?\\n]");
        List<String> sentences = new ArrayList<>();
        for (String item : raw) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) sentences.add(trimmed);
        }
        return sentences.isEmpty() ? Arrays.asList(text) : sentences;
    }

    private String joinSentences(List<String> sentences, int limit) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            if (i > 0) builder.append("；");
            builder.append(sentences.get(i));
        }
        return builder.toString();
    }

    private String buildDetailedSummary(List<String> sentences) {
        StringBuilder builder = new StringBuilder("核心内容分层梳理：\n");
        for (int i = 0; i < Math.min(5, sentences.size()); i++) {
            builder.append((i + 1)).append(". ").append(sentences.get(i)).append("\n");
        }
        builder.append("复习时优先抓定义、结论、方法和典型应用场景。");
        return builder.toString();
    }

    private List<String> extractKeyPoints(List<String> sentences) {
        List<String> points = new ArrayList<>();
        for (int i = 0; i < Math.min(4, sentences.size()); i++) {
            points.add(sentences.get(i));
        }
        return points.isEmpty() ? Arrays.asList("请提供更多文本内容") : points;
    }

    /* ==============================
     * Common Utils
     * ============================== */

    private Map<String, Object> card(String title, String value, String description) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("title", title);
        c.put("value", value);
        c.put("description", description);
        return c;
    }

    private Map<String, Object> metric(String label, Object value, String suffix) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("value", value);
        m.put("suffix", suffix);
        return m;
    }

    private Map<String, Object> recommendation(String title, String description) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("title", title);
        r.put("description", description);
        return r;
    }

    private Map<String, Object> planTask(String day, String focus, String weakPoint, String goal) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("day", day);
        item.put("focus", focus);
        item.put("task", "围绕「" + weakPoint + "」完成25分钟学习，关联目标「" + goal + "」。");
        item.put("deliverable", "输出3条笔记 + 1道自测题");
        return item;
    }

    private Map<String, Object> stats(Map<String, Object> state) { return (Map<String, Object>) state.get("stats"); }
    private void refreshMistakeCount(Map<String, Object> stats, int size) { stats.put("mistakeCount", size); }
    private void incrementStats(Map<String, Object> state, String key, int delta) {
        stats(state).put(key, toInt(stats(state).get(key)) + delta);
    }
    private List<Map<String, Object>> mistakes(Map<String, Object> state) { return list(state, "mistakes"); }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> list(Map<String, Object> state, String key) {
        Object value = state.get(key);
        if (value instanceof List) return (List<Map<String, Object>>) value;
        List<Map<String, Object>> next = new ArrayList<>();
        state.put(key, next);
        return next;
    }

    private void prependRecord(List<Map<String, Object>> records, Map<String, Object> record) {
        records.add(0, record);
        while (records.size() > 30) records.remove(records.size() - 1);
    }

    private String text(Object value, String fallback) {
        String candidate = value == null ? "" : String.valueOf(value).trim();
        return candidate.isEmpty() ? fallback : candidate;
    }

    private int toInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); } catch (Exception e) { return 0; }
    }

    private List<Map<String, Object>> recentActivity(Map<String, Object> state) {
        List<Map<String, Object>> activity = new ArrayList<>();
        addRecent(activity, list(state, "solveHistory"), "解题");
        addRecent(activity, list(state, "summaryHistory"), "摘要");
        addRecent(activity, list(state, "mistakes"), "错题");
        activity.sort((a, b) -> text(b.get("createdAt"), "").compareTo(text(a.get("createdAt"), "")));
        return activity.subList(0, Math.min(6, activity.size()));
    }

    private void addRecent(List<Map<String, Object>> target, List<Map<String, Object>> source, String type) {
        for (int i = 0; i < Math.min(2, source.size()); i++) {
            Map<String, Object> item = source.get(i);
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("type", type);
            card.put("title", text(item.get("question"), text(item.get("title"), type + "记录")));
            card.put("createdAt", text(item.get("createdAt"), ""));
            target.add(card);
        }
    }
}
