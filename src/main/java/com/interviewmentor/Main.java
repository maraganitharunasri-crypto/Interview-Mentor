package com.interviewmentor;

import com.interviewmentor.db.AppRepository;
import com.interviewmentor.db.RepositoryFactory;
import com.interviewmentor.server.ApiServer;
import com.interviewmentor.service.DemoDataSeeder;
import com.interviewmentor.util.Config;

import java.nio.file.Path;

/**
 * Application entry point for Interview Mentor - Technical Interview Preparation Trainer.
 */
public class Main {

    public static void main(String[] args) {
        Config config = Config.load();
        AppRepository repo = RepositoryFactory.create(config);
        DemoDataSeeder.ensureDemoUser(repo);

        Path staticRoot = Path.of("src", "main", "resources", "public");
        String host = config.serverHost();
        int port = config.serverPort();

        try {
            ApiServer server = new ApiServer(repo, host, port, staticRoot);
            server.start();

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[Interview Mentor] Shutting down...");
                server.stop();
            }));

            System.out.println("==============================================================");
            System.out.println("  Interview Mentor - Technical Interview Preparation Trainer");
            System.out.println("==============================================================");
            System.out.println("  URL        : http://" + host + ":" + port);
            System.out.println("  Database   : " + repo.backendDescription());
            System.out.println("  Questions  : " + repo.countQuestions() + " seeded across 6 tracks");
            System.out.println("  Demo Login : " + DemoDataSeeder.DEMO_EMAIL + " / " + DemoDataSeeder.DEMO_PASSWORD);
            System.out.println("==============================================================");
            System.out.println("  Press Ctrl+C to stop the server.");

            // Keep main thread alive
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.err.println("[Interview Mentor] Failed to start server: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
