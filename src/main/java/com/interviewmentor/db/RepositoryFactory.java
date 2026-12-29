package com.interviewmentor.db;

import com.interviewmentor.util.Config;

import java.nio.file.Path;

/**
 * Chooses MySQL JDBC repository when configured and reachable;
 * falls back cleanly to LocalFileRepository when db.mode=auto.
 */
public final class RepositoryFactory {

    private RepositoryFactory() {}

    public static AppRepository create(Config config) {
        String mode = config.dbMode();
        Path localPath = Path.of(config.localStorePath());

        if ("local".equals(mode)) {
            LocalFileRepository local = new LocalFileRepository(localPath, "configured db.mode=local");
            local.initialize();
            return local;
        }

        String driverError = null;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            MySqlRepository mysql = new MySqlRepository(config);
            mysql.initialize();
            return mysql;
        } catch (ClassNotFoundException e) {
            driverError = "MySQL JDBC driver not found on classpath — add mysql-connector-j JAR to lib/ or run via Maven";
        } catch (Exception e) {
            driverError = "MySQL server unreachable (" + e.getMessage() + ")";
        }

        if ("mysql".equals(mode)) {
            throw new IllegalStateException("db.mode=mysql required, but failed: " + driverError);
        }

        System.out.println("[Interview Mentor] MySQL unavailable: " + driverError);
        System.out.println("[Interview Mentor] Switching automatically to persistent local store: " + localPath);
        LocalFileRepository local = new LocalFileRepository(localPath, "MySQL offline — auto fallback");
        local.initialize();
        return local;
    }
}
