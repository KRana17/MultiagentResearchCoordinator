package org.example.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.*;
import org.example.models.AgentResult;
import org.example.models.Citation;
import org.example.models.ResearchContext;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SynthesisAgent {

    public AgentResult execute(ResearchContext context) {
        AnthropicClient client = AnthropicOkHttpClient.fromEnv();

        StringBuilder prompt = new StringBuilder();
        prompt.append("Synthesize the following research findings on the topic: ").append(context.topic()).append("\n\n");

        for (AgentResult result : context.results()) {
            prompt.append("=== ").append(result.agentName()).append(" ===\n");
            prompt.append(result.content()).append("\n\n");
        }

        prompt.append("Provide a coherent, unified synthesis that:\n")
              .append("1. Identifies key themes and patterns across all sources\n")
              .append("2. Highlights agreements and any contradictions\n")
              .append("3. Draws meaningful conclusions\n")
              .append("4. Notes gaps or areas needing further research");

        MessageCreateParams params = MessageCreateParams.builder()
                .model(Model.CLAUDE_HAIKU_4_5)
                .maxTokens(4096)
                .system("You are a research synthesis expert. Merge and synthesize findings from multiple research agents into a coherent, well-organized summary.")
                .addUserMessage(prompt.toString())
                .build();

        Message response = client.messages().create(params);

        String content = response.content().stream()
                .flatMap(b -> b.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining("\n"));

        List<Citation> allCitations = context.results().stream()
                .flatMap(r -> r.citations().stream())
                .collect(Collectors.toList());

        return new AgentResult("SynthesisAgent", content, allCitations);
    }
}
