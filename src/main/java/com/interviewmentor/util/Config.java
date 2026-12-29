package com.interviewmentor.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Loads application configuration from config/db.properties with environment variable overrides.
 */
public final class Config {
    private final Properties props = new Properties();

    private Config() {
        Path configPath = Path.of("config", "db.properties");
        if (Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("[Config] Could not read config/db.properties: " + e.getMessage());
            }
        }
    }

    public static Config load() {
        return new Config();
    }

    public String get(String key, String envKey, String defaultValue) {
        String env = envKey == null ? null : System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String val = props.getProperty(key);
        return (val == null || val.isBlank()) ? defaultValue : val.trim();
    }

    public int getInt(String key, String envKey, int defaultValue) {
        String val = get(key, envKey, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public String dbMode() { return get("db.mode", "IM_DB_MODE", "auto").toLowerCase(); }
    public String dbHost() { return get("db.host", "IM_DB_HOST", "localhost"); }
    public int dbPort() { return getInt("db.port", "IM_DB_PORT", 3306); }
    public String dbName() { return get("db.name", "IM_DB_NAME", "interview_mentor"); }
    public String dbUser() { return get("db.user", "IM_DB_USER", "root"); }
    public String dbPassword() {
        String env = System.getenv("IM_DB_PASSWORD");
        if (env != null) return env;
        return props.getProperty("db.password", "");
    }
    public String dbParams() {
        return get("db.params", "IM_DB_PARAMS",
                "useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8");
    }
    public String jdbcUrl() {
        return "jdbc:mysql://" + dbHost() + ":" + dbPort() + "/" + dbName() + "?" + dbParams();
    }
    public String jdbcBaseUrl() {
        return "jdbc:mysql://" + dbHost() + ":" + dbPort() + "/?" + dbParams();
    }

    public String serverHost() { return get("server.host", "IM_SERVER_HOST", "127.0.0.1"); }
    public int serverPort() { return getInt("server.port", "IM_SERVER_PORT", 8080); }
    public String localStorePath() { return get("local.store.path", "IM_LOCAL_STORE", "data/interview_mentor_store.json"); }
}
