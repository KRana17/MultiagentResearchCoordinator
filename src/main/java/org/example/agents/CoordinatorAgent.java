package org.example.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.models.AgentResult;
import org.example.models.ResearchContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CoordinatorAgent {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final List<AgentResult> gathered = new ArrayList<>();

    public String coordinate(String topic) {
        AnthropicClient client = AnthropicOkHttpClient.fromEnv();

        Tool webResearchTool = buildTool("delegate_web_research",
                "Delegate a web research subtask to the WebResearchAgent",
                Map.of("subtask", Map.of("type", "string", "description", "The specific research subtask or question to investigate")),
                List.of("subtask"));

        Tool docAnalysisTool = buildTool("delegate_document_analysis",
                "Delegate document analysis to the DocumentAnalysisAgent",
                Map.of("subtask", Map.of("type", "string", "description", "Description of what documents to analyze and what to extract")),
                List.of("subtask"));

        Tool synthesizeTool = buildTool("synthesize_findings",
                "Synthesize all gathered research findings into a unified summary",
                Map.of("notes", Map.of("type", "string", "description", "Optional notes or focus areas for synthesis")),
                List.of());

        Tool reportTool = buildTool("generate_final_report",
                "Generate the final Markdown research report from synthesized findings",
                Map.of("notes", Map.of("type", "string", "description", "Optional notes or formatting instructions for the report")),
                List.of());

        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(Model.CLAUDE_SONNET_4_6)
                .maxTokens(8192)
                .system("""
                        You are a research coordinator. Your job is to orchestrate multiple specialized agents to produce a comprehensive research report.

                        Workflow:
                        1. Use delegate_web_research 1-2 times to gather web-based information
                        2. Use delegate_document_analysis once to analyze relevant documents
                        3. Use synthesize_findings to merge all results
                        4. Use generate_final_report to produce the final Markdown report

                        Always complete all 4 steps in order.
                        """)
                .addTool(webResearchTool)
                .addTool(docAnalysisTool)
                .addTool(synthesizeTool)
                .addTool(reportTool)
                .addUserMessage("Conduct comprehensive research on: " + topic);

        String finalReport = "";
        Message lastResponse = null;

        while (true) {
            Message response = client.messages().create(builder.build());
            lastResponse = response;
            StopReason stopReason = response.stopReason().orElse(StopReason.END_TURN);

            if (stopReason == StopReason.TOOL_USE) {
                List<ContentBlockParam> assistantBlocks = response.content().stream()
                        .map(ContentBlock::toParam)
                        .collect(Collectors.toList());
                List<ContentBlockParam> toolResults = new ArrayList<>();

                for (ContentBlock block : response.content()) {
                    block.toolUse().ifPresent(tu -> {
                        String result = dispatchTool(tu.name(), tu._input().toString(), topic);
                        if (tu.name().equals("generate_final_report")) {
                            // capture the report content from the subagent
                        }
                        toolResults.add(ContentBlockParam.ofToolResult(
                                ToolResultBlockParam.builder()
                                        .toolUseId(tu.id())
                                        .content(result)
                                        .build()));
                    });
                }
                builder.addAssistantMessageOfBlockParams(assistantBlocks);
                builder.addUserMessageOfBlockParams(toolResults);
            } else {
                break;
            }
        }

        // The final report is embedded in the gathered results from generate_final_report
        AgentResult reportResult = gathered.stream()
                .filter(r -> r.agentName().equals("ReportGenerationAgent"))
                .findFirst()
                .orElse(null);

        if (reportResult != null) {
            return reportResult.content();
        }

        // Fallback: extract text from last coordinator response
        return lastResponse == null ? "" : lastResponse.content().stream()
                .flatMap(b -> b.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining("\n"));
    }

    private String dispatchTool(String toolName, String inputJson, String topic) {
        try {
            Map<?, ?> input = MAPPER.readValue(inputJson, Map.class);
            String subtask = input.containsKey("subtask") ? (String) input.get("subtask") : topic;

            switch (toolName) {
                case "delegate_web_research": {
                    AgentResult result = new WebResearchAgent().execute(subtask);
                    gathered.add(result);
                    return "WebResearchAgent completed. Summary: " + result.content();
                }
                case "delegate_document_analysis": {
                    AgentResult result = new DocumentAnalysisAgent().execute(subtask);
                    gathered.add(result);
                    return "DocumentAnalysisAgent completed. Summary: " + result.content();
                }
                case "synthesize_findings": {
                    ResearchContext context = new ResearchContext(topic, new ArrayList<>(gathered));
                    AgentResult result = new SynthesisAgent().execute(context);
                    gathered.add(result);
                    return "SynthesisAgent completed. Synthesis: " + result.content();
                }
                case "generate_final_report": {
                    AgentResult synthesisResult = gathered.stream()
                            .filter(r -> r.agentName().equals("SynthesisAgent"))
                            .findFirst()
                            .orElse(gathered.isEmpty() ? new AgentResult("fallback", "No data gathered", List.of())
                                    : gathered.get(gathered.size() - 1));
                    AgentResult result = new ReportGenerationAgent().execute(synthesisResult, topic);
                    gathered.add(result);
                    return "Report generated successfully. Length: " + result.content().length() + " characters.";
                }
                default:
                    return "Unknown tool: " + toolName;
            }
        } catch (Exception e) {
            return "Error executing " + toolName + ": " + e.getMessage();
        }
    }

    private static Tool buildTool(String name, String description,
                                   Map<String, Object> properties, List<String> required) {
        Tool.InputSchema.Properties.Builder propsBuilder = Tool.InputSchema.Properties.builder();
        properties.forEach((k, v) -> propsBuilder.putAdditionalProperty(k, JsonValue.from(v)));

        return Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(Tool.InputSchema.builder()
                        .type(JsonValue.from("object"))
                        .properties(propsBuilder.build())
                        .required(required)
                        .build())
                .build();
    }
}
