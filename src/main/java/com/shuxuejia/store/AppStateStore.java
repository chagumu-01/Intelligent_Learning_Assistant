package com.shuxuejia.store;

import com.shuxuejia.server.JsonUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AppStateStore {
    private final Path dataFile;
    private Map<String, Object> state;

    public AppStateStore() throws IOException {
        Path dataDir = Paths.get("data");
        if (!Files.exists(dataDir)) {
            Files.createDirectories(dataDir);
        }
        this.dataFile = dataDir.resolve("app-state.json");
        this.state = loadOrCreate();
    }

    public synchronized Map<String, Object> readState() {
        return deepCopyMap(state);
    }

    public synchronized void writeState(Map<String, Object> nextState) {
        this.state = deepCopyMap(nextState);
        persist();
    }

    private Map<String, Object> loadOrCreate() throws IOException {
        if (Files.exists(dataFile)) {
            String json = new String(Files.readAllBytes(dataFile), StandardCharsets.UTF_8).trim();
            if (!json.isEmpty()) {
                try {
                    Object parsed = JsonUtils.parse(json);
                    if (parsed instanceof Map) {
                        return ensureDefaults((Map<String, Object>) parsed);
                    }
                } catch (Exception ignored) {
                    // Ignore malformed legacy content and recreate defaults.
                }
            }
        }
        Map<String, Object> defaults = createDefaults();
        writeState(defaults);
        return defaults;
    }

    private void persist() {
        try {
            Files.write(dataFile, JsonUtils.stringify(state).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to persist app state", e);
        }
    }

    private Map<String, Object> createDefaults() {
        Map<String, Object> defaults = new LinkedHashMap<String, Object>();
        Map<String, Object> profile = new LinkedHashMap<String, Object>();
        profile.put("name", "学习者");
        profile.put("grade", "高一");
        profile.put("goal", "稳步提升数理化理解与解题能力");
        profile.put("targetExamDate", "");
        profile.put("bio", "先从今天的一道题开始。");
        profile.put("darkMode", Boolean.FALSE);
        profile.put("eyeCareMode", Boolean.TRUE);
        defaults.put("profile", profile);
        defaults.put("mistakes", new ArrayList<Object>());
        defaults.put("solveHistory", new ArrayList<Object>());
        defaults.put("summaryHistory", new ArrayList<Object>());
        defaults.put("plans", new ArrayList<Object>());
        defaults.put("chatHistory", new ArrayList<Object>());
        defaults.put("cozeSessions", new LinkedHashMap<String, Object>());
        defaults.put("stats", createStats());
        return defaults;
    }

    private Map<String, Object> createStats() {
        Map<String, Object> stats = new LinkedHashMap<String, Object>();
        stats.put("studyMinutes", 125);
        stats.put("solvedCount", 0);
        stats.put("summaryCount", 0);
        stats.put("mistakeCount", 0);
        stats.put("correctCount", 0);
        return stats;
    }

    private Map<String, Object> ensureDefaults(Map<String, Object> loaded) {
        Map<String, Object> defaults = createDefaults();
        defaults.putAll(loaded);
        return defaults;
    }

    private Map<String, Object> deepCopyMap(Map<String, Object> original) {
        Map<String, Object> copy = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, Object> entry : original.entrySet()) {
            copy.put(entry.getKey(), deepCopyValue(entry.getValue()));
        }
        return copy;
    }

    private Object deepCopyValue(Object value) {
        if (value instanceof Map) {
            return deepCopyMap((Map<String, Object>) value);
        }
        if (value instanceof List) {
            List<Object> next = new ArrayList<Object>();
            for (Object item : (List<?>) value) {
                next.add(deepCopyValue(item));
            }
            return next;
        }
        return value;
    }
}
