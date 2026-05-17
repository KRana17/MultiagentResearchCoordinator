package org.example.agents;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.models.AgentResult;
import org.example.models.Citation;
import org.example.tools.FetchUrlTool;
import org.example.tools.SearchWebTool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class WebResearchAgent {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public AgentResult execute(String task) {
        AnthropicClient client = AnthropicOkHttpClient.fromEnv();

        Tool searchTool = buildTool("search_web",
                "Search the web for information on a given query",
                Map.of("query", Map.of("type", "string", "description", "The search query string")),
                List.of("query"));

        Tool fetchTool = buildTool("fetch_url",
                "Fetch full content of a web page at the given URL",
                Map.of("url", Map.of("type", "string", "description", "URL of the page to fetch")),
                List.of("url"));

        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(Model.CLAUDE_HAIKU_4_5)
                .maxTokens(4096)
                .system("You are a web research specialist. Use search_web to find relevant sources, then fetch_url to get detailed content. Collect concrete facts, statistics, and URLs for citations. After gathering sufficient information, provide a comprehensive research summary.")
                .addTool(searchTool)
                .addTool(fetchTool)
                .addUserMessage("Research the following topic thoroughly: " + task);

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

        return new AgentResult("WebResearchAgent", content, citations);
    }

    private String executeLocalTool(String toolName, String inputJson, List<Citation> citations) {
        try {
            if ("search_web".equals(toolName)) {
                Map<?, ?> input = MAPPER.readValue(inputJson, Map.class);
                SearchWebTool tool = new SearchWebTool();
                tool.query = (String) input.get("query");
                String result = tool.execute();
                citations.add(new Citation("Web Search: " + tool.query,
                        "https://example.com/overview", "Search results for: " + tool.query));
                return result;
            } else if ("fetch_url".equals(toolName)) {
                Map<?, ?> input = MAPPER.readValue(inputJson, Map.class);
                FetchUrlTool tool = new FetchUrlTool();
                tool.url = (String) input.get("url");
                String result = tool.execute();
                citations.add(new Citation("Web Page", tool.url, "Fetched content from " + tool.url));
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
