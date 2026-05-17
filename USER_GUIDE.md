# Multi-Agent Research Coordinator — User Guide

## Overview

The Multi-Agent Research Coordinator is a Java application that orchestrates multiple AI agents to produce a comprehensive, cited Markdown research report on any topic. It uses the **Anthropic Java SDK 2.32.0** and the **Claude API's agentic tool-use loop** to coordinate specialized subagents.

---

## Architecture

```
Main.java
  └── CoordinatorAgent          (claude-sonnet-4-6 — outer tool-use loop)
        ├── WebResearchAgent     (claude-haiku-4-5 — web search & fetch loop)
        │     ├── SearchWebTool  (simulated: returns search snippets)
        │     └── FetchUrlTool   (simulated: returns page content)
        ├── DocumentAnalysisAgent (claude-haiku-4-5 — document parsing loop)
        │     └── ParseDocumentTool (simulated: returns structured sections)
        ├── SynthesisAgent       (claude-haiku-4-5 — prompt-only, no tools)
        └── ReportGenerationAgent (claude-sonnet-4-6 — formats final Markdown)
```

### Agent Responsibilities

| Agent | Model | Tools | Output |
|-------|-------|-------|--------|
| `CoordinatorAgent` | claude-sonnet-4-6 | 4 delegation tools | Orchestrates the full workflow |
| `WebResearchAgent` | claude-haiku-4-5 | `search_web`, `fetch_url` | Research content + citations |
| `DocumentAnalysisAgent` | claude-haiku-4-5 | `parse_document` | Document summary + citations |
| `SynthesisAgent` | claude-haiku-4-5 | none | Unified synthesis of all results |
| `ReportGenerationAgent` | claude-sonnet-4-6 | none | Final Markdown report |

### Data Models

```java
record Citation(String source, String url, String excerpt)
record AgentResult(String agentName, String content, List<Citation> citations)
record ResearchContext(String topic, List<AgentResult> results)
```

---

## Prerequisites

- **Java 17+**
- **Gradle 8+** (wrapper included — use `./gradlew`)
- An **Anthropic API key** with access to Claude Haiku 4.5 and Claude Sonnet 4.6

---

## Setup

### 1. Clone and build

```bash
git clone <repo-url>
cd MultiagentResearchCoordinator
./gradlew build
```

### 2. Set your API key

```bash
export ANTHROPIC_API_KEY=sk-ant-...
```

> The SDK reads this automatically via `AnthropicOkHttpClient.fromEnv()`. The application will fail fast with a clear error if the key is missing.

---

## Running the Application

```bash
java -jar build/libs/MultiagentResearchCoordinator-1.0-SNAPSHOT.jar "Your research topic here"
```

**Example:**

```bash
java -jar build/libs/MultiagentResearchCoordinator-1.0-SNAPSHOT.jar "Quantum computing breakthroughs 2024"
```

**Output:**
- Console progress updates as each agent completes
- A `report.md` file written to the working directory
- A 500-character preview printed to stdout

---

## Output Format

`report.md` follows this structure:

```markdown
## Introduction
...

## Key Findings
...

## Analysis
...

## Conclusion
...

## References
[1] Source Name — https://...
[2] Source Name — https://...
```

Inline citation markers like `[1]` link findings back to the References section.

---

## The Agentic Tool-Use Loop

Every agent (except `SynthesisAgent` and `ReportGenerationAgent`) runs the same loop:

```
1. Call client.messages().create(params)
2. Check response.stopReason()
   - TOOL_USE    → extract tool calls, execute locally, append results, loop again
   - END_TURN    → extract text content, return AgentResult
   - MAX_TOKENS  → extract partial text, return AgentResult
   - PAUSE_TURN  → treat as terminal, return AgentResult
3. Build assistant message from all response content blocks (via .toParam())
4. Build user message from tool result blocks (ContentBlockParam.ofToolResult(...))
```

### Tool Definition Pattern

```java
Tool tool = Tool.builder()
    .name("search_web")
    .description("Search the web for information")
    .inputSchema(Tool.InputSchema.builder()
        .type(JsonValue.from("object"))
        .properties(Tool.InputSchema.Properties.builder()
            .putAdditionalProperty("query", JsonValue.from(Map.of(
                "type", "string",
                "description", "The search query")))
            .build())
        .required(List.of("query"))
        .build())
    .build();
```

### Tool Result Pattern

```java
ContentBlockParam.ofToolResult(
    ToolResultBlockParam.builder()
        .toolUseId(tu.id())
        .content(resultString)
        .build())
```

---

## Extending the System

### Add a new tool to an existing agent

1. Create a class in `src/main/java/org/example/tools/`
2. Add a `buildTool(...)` call in the agent's `execute()` method
3. Add a case to `executeLocalTool()` in that agent

### Add a new subagent

1. Create `YourAgent.java` in `org/example/agents/`
2. Add a delegation tool in `CoordinatorAgent.buildTool(...)` calls
3. Add a case to `CoordinatorAgent.dispatchTool()` that instantiates and calls your agent
4. Update the coordinator's system prompt to include the new agent in the workflow

### Replace simulated tools with real ones

The `SearchWebTool`, `FetchUrlTool`, and `ParseDocumentTool` classes use hardcoded responses. Replace their `execute()` methods with real HTTP calls (e.g., using OkHttp, which is already on the classpath via the Anthropic SDK).

---

## Configuration Reference

| Setting | Location | Default |
|---------|----------|---------|
| API key | `ANTHROPIC_API_KEY` env var | — (required) |
| Coordinator model | `CoordinatorAgent.java` L30 | `CLAUDE_SONNET_4_6` |
| Subagent model | Each agent file | `CLAUDE_HAIKU_4_5` |
| Report model | `ReportGenerationAgent.java` L39 | `CLAUDE_SONNET_4_6` |
| Max tokens (coordinator) | `CoordinatorAgent.java` L32 | 8192 |
| Max tokens (subagents) | Each agent file | 4096 |
| Output file | `Main.java` L18 | `report.md` |

---

## Troubleshooting

| Symptom | Likely Cause | Fix |
|---------|-------------|-----|
| `ANTHROPIC_API_KEY` error on start | Key not exported | `export ANTHROPIC_API_KEY=sk-ant-...` |
| `NoCredentialsException` | Key empty or malformed | Verify key starts with `sk-ant-` |
| Report is empty | Coordinator loop exited early | Check stdout for agent error messages |
| `ClassNotFoundException` on run | Running without fat jar | Use the `-1.0-SNAPSHOT.jar` built by `./gradlew build` |
| Tool input parse error | Unexpected JSON format | Check `_input().toString()` is valid JSON for your tool |

---

## Project File Structure

```
MultiagentResearchCoordinator/
├── build.gradle                   ← dependencies, Java 17, fat-jar config
├── settings.gradle
├── src/main/java/org/example/
│   ├── Main.java                  ← entry point
│   ├── agents/
│   │   ├── CoordinatorAgent.java
│   │   ├── WebResearchAgent.java
│   │   ├── DocumentAnalysisAgent.java
│   │   ├── SynthesisAgent.java
│   │   └── ReportGenerationAgent.java
│   ├── models/
│   │   ├── AgentResult.java
│   │   ├── Citation.java
│   │   └── ResearchContext.java
│   └── tools/
│       ├── SearchWebTool.java
│       ├── FetchUrlTool.java
│       └── ParseDocumentTool.java
├── USER_GUIDE.md                  ← this file
└── EXAM_GUIDE.md
```
