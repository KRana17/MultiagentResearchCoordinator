package org.example.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.models.AgentResult;
import org.example.models.Citation;
import org.example.tools.ParseDocumentTool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DocumentAnalysisAgent {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public AgentResult execute(String task) {
        AnthropicClient client = AnthropicOkHttpClient.fromEnv();

        Tool parseTool = buildTool("parse_document",
                "Parse a document and extract its structured content",
                Map.of(
                        "documentPath", Map.of("type", "string", "description", "File path or identifier of the document"),
                        "focusTopic", Map.of("type", "string", "description", "Optional topic to focus on within the document")
                ),
                List.of("documentPath"));

        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(Model.CLAUDE_HAIKU_4_5)
                .maxTokens(4096)
                .system("You are a document analysis specialist. Use parse_document to extract and analyze document content. Identify key findings, methodology, and conclusions. Provide a structured summary with source attribution.")
                .addTool(parseTool)
                .addUserMessage("Analyze documents relevant to: " + task);

        List<Citation> citations = new ArrayList<>();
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
                        String result = executeLocalTool(tu.name(), tu._input().toString(), citations);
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

        String content = lastResponse == null ? "" : lastResponse.content().stream()
                .flatMap(b -> b.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining("\n"));

        return new AgentResult("DocumentAnalysisAgent", content, citations);
    }

    private String executeLocalTool(String toolName, String inputJson, List<Citation> citations) {
        try {
            if ("parse_document".equals(toolName)) {
                Map<?, ?> input = MAPPER.readValue(inputJson, Map.class);
                ParseDocumentTool tool = new ParseDocumentTool();
                tool.documentPath = (String) input.get("documentPath");
                tool.focusTopic = input.containsKey("focusTopic") ? (String) input.get("focusTopic") : "";
                String result = tool.execute();
                citations.add(new Citation("Document: " + tool.documentPath,
                        "file://" + tool.documentPath, "Parsed from document " + tool.documentPath));
                return result;
            }
        } catch (Exception e) {
            return "Error executing tool: " + e.getMessage();
        }
        return "Unknown tool: " + toolName;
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
