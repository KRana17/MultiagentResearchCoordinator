package org.example;

import org.example.agents.CoordinatorAgent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {

    public static void main(String[] args) throws IOException {
        if (System.getenv("ANTHROPIC_API_KEY") == null) {
            System.err.println("Error: ANTHROPIC_API_KEY environment variable is not set.");
            System.exit(1);
        }

        String topic = args.length > 0 ? String.join(" ", args) : "Artificial intelligence trends 2024";
        System.out.println("Starting research coordination for topic: " + topic);

        CoordinatorAgent coordinator = new CoordinatorAgent();
        String report = coordinator.coordinate(topic);

        Path reportPath = Path.of("report.md");
        Files.writeString(reportPath, report);

        System.out.println("Research complete. Report saved to: " + reportPath.toAbsolutePath());
        System.out.println("\n--- Report Preview (first 500 chars) ---");
        System.out.println(report.length() > 500 ? report.substring(0, 500) + "..." : report);
    }
}
