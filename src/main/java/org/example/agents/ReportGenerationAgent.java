package org.example.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.*;
import org.example.models.AgentResult;
import org.example.models.Citation;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class ReportGenerationAgent {

    public AgentResult execute(AgentResult synthesisResult, String topic) {
        AnthropicClient client = AnthropicOkHttpClient.fromEnv();

        List<Citation> citations = synthesisResult.citations();

        StringBuilder citationList = new StringBuilder();
        IntStream.range(0, citations.size()).forEach(i -> {
            Citation c = citations.get(i);
            citationList.append(String.format("[%d] %s — %s\n", i + 1, c.source(), c.url()));
        });

        String prompt = String.format("""
                Generate a professional Markdown research report on: %s

                Use this synthesized research:
                %s

                Available citations:
                %s

                The report MUST include these sections:
                ## Introduction
                ## Key Findings
                ## Analysis
                ## Conclusion
                ## References

                Use [N] citation markers inline where relevant. The References section must list all citations numbered [1], [2], etc.
                """, topic, synthesisResult.content(), citationList);

        MessageCreateParams params = MessageCreateParams.builder()
                .model(Model.CLAUDE_SONNET_4_6)
                .maxTokens(4096)
                .system("You are a professional research report writer. Generate clear, well-structured Markdown reports with proper citations.")
                .addUserMessage(prompt)
                .build();

        Message response = client.messages().create(params);

        String reportContent = response.content().stream()
                .flatMap(b -> b.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining("\n"));

        return new AgentResult("ReportGenerationAgent", reportContent, citations);
    }
}
