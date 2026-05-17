# Claude Certified Architect — Exam Guide
## Multi-Agent Research Coordinator Scenario

**Exam Domain Alignment:** Anthropic Claude Certified Architect  
**Scenario:** Multi-Agent Research Coordinator (Java, Anthropic SDK 2.32.0)  
**Format:** 20 multiple-choice questions | Single best answer unless stated  
**Passing guidance:** 80% (16/20)

---

## Domain Coverage

| Domain | Questions | Weight |
|--------|-----------|--------|
| Agentic tool-use loop design | Q1–Q5 | 25% |
| Multi-agent orchestration patterns | Q6–Q9 | 20% |
| Model selection and cost optimization | Q10–Q12 | 15% |
| Safety, reliability, and error handling | Q13–Q15 | 15% |
| Data modeling and agent communication | Q16–Q18 | 15% |
| SDK internals and API mechanics | Q19–Q20 | 10% |

---

## Questions

---

### Q1 — Agentic Tool-Use Loop

In the `WebResearchAgent`, the tool-use loop checks `response.stopReason()` after every API call. Which `StopReason` value indicates that Claude has invoked one or more tools and the loop **must** continue?

- A) `END_TURN`
- B) `MAX_TOKENS`
- C) `TOOL_USE`
- D) `PAUSE_TURN`

**Answer: C**

> `StopReason.TOOL_USE` means Claude produced tool-use blocks and is waiting for results. The loop must execute the tools, append tool results as a user message, and call the API again. `END_TURN` means Claude finished naturally. `MAX_TOKENS` and `PAUSE_TURN` are terminal conditions that should break the loop.

---

### Q2 — Stop Reason Handling

In this system, `MAX_TOKENS` and `PAUSE_TURN` are treated identically to `END_TURN` — the loop breaks and the partial text content is returned. Which of the following is the most important reason to handle `MAX_TOKENS` separately in a production system?

- A) `MAX_TOKENS` responses contain no text and must be discarded
- B) Partial responses may be usable but the architect should log a warning and potentially retry with a higher token limit
- C) `MAX_TOKENS` causes the SDK to throw a checked exception that must be caught
- D) Claude automatically retries internally when `MAX_TOKENS` is reached

**Answer: B**

> When `stop_reason` is `max_tokens`, the response is truncated. In production, you should log the event, decide whether the partial output is usable, and consider increasing `maxTokens` or splitting the task into smaller subtasks. The SDK does not throw or retry automatically.

---

### Q3 — Assistant Message Construction

After Claude returns a `TOOL_USE` response containing both a `TextBlock` and a `ToolUseBlock`, what must be included in the assistant message you append to the conversation history before adding tool results?

- A) Only the `ToolUseBlock` — text blocks are not needed in history
- B) All content blocks from the response, converted via `.toParam()`
- C) A new synthetic message with only the tool names
- D) Nothing — the SDK tracks conversation history automatically

**Answer: B**

> The Claude API requires that you replay the full assistant turn exactly as received. Omitting any block (including text) breaks the conversation structure and will cause an API validation error. `ContentBlock.toParam()` converts each block to its `ContentBlockParam` equivalent for inclusion in `addAssistantMessageOfBlockParams(...)`.

---

### Q4 — Tool Input Parsing

In `WebResearchAgent`, tool inputs are extracted with `tu._input().toString()` and parsed using Jackson's `ObjectMapper`. What type does `tu._input()` return in the Anthropic Java SDK 2.32.0?

- A) `String`
- B) `Map<String, Object>`
- C) `JsonValue`
- D) `JsonNode`

**Answer: C**

> `ToolUseBlock._input()` returns a `com.anthropic.core.JsonValue`, which is the SDK's internal JSON wrapper. It must be converted to a string (`.toString()`) or handled via Jackson before use. It is not a plain `String` or Java `Map`.

---

### Q5 — Tool Result Injection

Which SDK method is used to wrap a `ToolResultBlockParam` into a `ContentBlockParam` so it can be included in the next user message turn?

- A) `ContentBlockParam.ofText(...)`
- B) `ContentBlockParam.ofToolUse(...)`
- C) `ContentBlockParam.ofToolResult(...)`
- D) `MessageParam.ofToolResult(...)`

**Answer: C**

> `ContentBlockParam.ofToolResult(ToolResultBlockParam)` is the correct factory method. The resulting `ContentBlockParam` is added to a list passed to `builder.addUserMessageOfBlockParams(...)` to form the tool-result turn.

---

### Q6 — Coordinator Pattern

In this system the `CoordinatorAgent` delegates to subagents by exposing them as **tools**. What is the primary architectural advantage of this design over direct method orchestration?

- A) It eliminates the need for a separate synthesis step
- B) Claude can autonomously decide the order, number, and parameters of subagent calls based on context
- C) It avoids API costs because tool calls are processed locally
- D) It allows subagents to call back into the coordinator without circular dependency

**Answer: B**

> By exposing subagents as tools, the coordinator's system prompt describes the goal and the model decides how many times and in what order to invoke each subagent. This is the core value of the agentic loop: Claude drives the orchestration strategy rather than the developer hard-coding a fixed sequence.

---

### Q7 — Circular Dependency Prevention

Which design constraint in this system explicitly prevents circular dependencies between agents?

- A) All agents share a single `AnthropicClient` instance
- B) Subagents use `claude-haiku-4-5` while the coordinator uses `claude-sonnet-4-6`
- C) Only the coordinator instantiates subagents; subagents never reference each other or the coordinator
- D) The `ResearchContext` record is immutable

**Answer: C**

> The one-directional dependency rule — coordinator calls subagents, never the reverse — is the architectural constraint that eliminates circular dependency risk. Model choice and immutability are good practices but do not prevent circular calls.

---

### Q8 — State Accumulation

`CoordinatorAgent` maintains a `List<AgentResult> gathered` field. What is the role of this list in the multi-agent workflow?

- A) It caches API responses to avoid duplicate calls
- B) It accumulates each subagent's results so `SynthesisAgent` receives all prior findings
- C) It stores tool definitions to avoid rebuilding them on each loop iteration
- D) It tracks which `stop_reason` values have been encountered

**Answer: B**

> `gathered` grows as each delegation tool completes. When `synthesize_findings` is invoked, `new ResearchContext(topic, gathered)` passes the full accumulated history to `SynthesisAgent`. When `generate_final_report` is invoked, it finds the `SynthesisAgent` result in `gathered` to pass to `ReportGenerationAgent`.

---

### Q9 — Agent Communication Contract

`SynthesisAgent.execute()` accepts a `ResearchContext` rather than a plain `String`. What design principle does this reflect?

- A) Dependency injection — context is constructed externally and injected
- B) Typed agent communication — passing a structured record enforces what data subagents need and prevents misuse
- C) Immutability — records cannot be modified after creation
- D) Serialization — records are easier to convert to JSON than plain classes

**Answer: B**

> Using a typed `ResearchContext` record makes the contract explicit: `SynthesisAgent` requires a topic string and a list of prior `AgentResult` objects. Callers cannot accidentally pass raw strings or incomplete data. This is the key benefit of typed agent communication contracts over stringly-typed interfaces.

---

### Q10 — Model Selection Strategy

The coordinator uses `claude-sonnet-4-6` while subagents (`WebResearchAgent`, `DocumentAnalysisAgent`, `SynthesisAgent`) use `claude-haiku-4-5`. What is the primary justification for this split?

- A) Haiku supports tool use; Sonnet does not
- B) The coordinator makes high-stakes orchestration decisions requiring stronger reasoning; subagents perform bounded, repetitive tasks where Haiku's speed and cost are preferable
- C) Sonnet has a larger context window needed for multi-turn tool-use loops
- D) Haiku is required for parallel agent execution

**Answer: B**

> This is a cost-performance optimization pattern. The coordinator decides which agents to call, in what order, and with what parameters — a reasoning-heavy task that benefits from Sonnet. Subagents perform well-defined, bounded tasks (search, parse, synthesize a given input) where Haiku is sufficient and meaningfully cheaper.

---

### Q11 — Token Budget Allocation

`CoordinatorAgent` sets `maxTokens(8192)` while subagents set `maxTokens(4096)`. What is the reasoning behind giving the coordinator a higher limit?

- A) The coordinator must hold the full conversation history including all subagent tool results, which grows with each delegation round
- B) Sonnet requires a minimum of 8192 tokens to operate
- C) Higher limits prevent `TOOL_USE` stop reasons
- D) The coordinator's system prompt is longer and consumes more tokens

**Answer: A**

> The coordinator's conversation context accumulates: system prompt + user message + each assistant turn (with tool use blocks) + each tool result turn. After 4 delegation rounds, the context is significantly larger than a single-turn subagent conversation. Allocating 8192 tokens for output ensures the coordinator can still produce a complete final response after the context has grown.

---

### Q12 — Report Generation Model Choice

`ReportGenerationAgent` uses `claude-sonnet-4-6` rather than `claude-haiku-4-5`. Which factor most justifies this choice?

- A) Sonnet is required for Markdown output
- B) Report generation requires coherent long-form writing, proper citation integration, and structured section formatting — tasks where Sonnet produces measurably higher quality output
- C) Haiku cannot handle prompts longer than 1000 characters
- D) Sonnet has built-in Markdown rendering

**Answer: B**

> The final report is the user-facing artifact. Quality, coherence, and proper citation placement matter significantly here. Unlike the bounded search or parse tasks performed by subagents, report generation requires sustained narrative quality across multiple sections — a task where the capability gap between Haiku and Sonnet is most visible.

---

### Q13 — Fail-Fast Safety

`Main.java` checks for `ANTHROPIC_API_KEY` at startup and calls `System.exit(1)` if missing. What architectural principle does this implement?

- A) Defense in depth — checking the key at multiple layers
- B) Fail-fast — detect and surface configuration errors before any computation begins
- C) Circuit breaking — preventing cascading failures across agents
- D) Idempotency — ensuring the same result regardless of environment

**Answer: B**

> Fail-fast means detecting invalid preconditions at the earliest possible point. Checking the API key before creating any agent or making any API call surfaces the error immediately with a clear message, rather than letting it surface as a cryptic `NoCredentialsException` deep inside the first subagent call.

---

### Q14 — Tool Error Handling

In `WebResearchAgent.executeLocalTool()`, any exception from tool execution is caught and returned as the string `"Error executing tool: " + e.getMessage()`. What is the consequence of this approach?

- A) The API call fails immediately
- B) Claude receives the error string as a tool result and can decide how to respond — potentially retrying or proceeding without that data
- C) The tool-use loop exits immediately
- D) The conversation history becomes corrupted

**Answer: B**

> Returning an error string as the tool result is a valid and recommended pattern. Claude sees the error as content, can reason about it, and may choose to retry with different parameters, skip that source, or note the limitation in its response. The conversation remains valid. If you threw an exception instead, you would need to handle it at the loop level and would likely lose the tool call from the history.

---

### Q15 — Production Readiness Gap

The simulated tools (`SearchWebTool`, `FetchUrlTool`, `ParseDocumentTool`) return hardcoded responses. When replacing them with real implementations, which concern is most critical for a production Claude Certified Architect to address?

- A) Real tool calls may take longer — implement timeouts and handle `IOException` gracefully within `executeLocalTool()`
- B) Real tools require a different `ContentBlockParam` type
- C) Real tool responses must be shorter than 100 characters
- D) Real tools cannot be called inside a tool-use loop

**Answer: A**

> Real HTTP calls (web search APIs, URL fetchers, document stores) introduce latency, network failures, rate limits, and timeouts. Each must be caught within `executeLocalTool()` and returned as an error string rather than thrown, so the agentic loop can continue. This is the most operationally significant change when moving from simulation to production.

---

### Q16 — Record Immutability

`AgentResult`, `Citation`, and `ResearchContext` are defined as Java records. What is the most important consequence of this choice for agent communication?

- A) Records are automatically serialized to JSON by the SDK
- B) Records are immutable — once created by a subagent, their content cannot be accidentally mutated by the coordinator or another agent
- C) Records enable structural pattern matching in switch expressions
- D) Records are faster to instantiate than regular classes

**Answer: B**

> In a multi-agent system where multiple agents read shared results, immutability prevents one agent from modifying another's output. `CoordinatorAgent.gathered` is a mutable list, but each `AgentResult` in it is an immutable record — the list grows but its entries cannot be altered after creation.

---

### Q17 — Citation Propagation

Citations collected by `WebResearchAgent` and `DocumentAnalysisAgent` ultimately appear in the final report. Trace the propagation path:

- A) Citations → `AgentResult` → `gathered` list → `ResearchContext` → `SynthesisAgent` (merges all citations) → `ReportGenerationAgent` receives merged citations
- B) Citations are passed directly from subagents to `ReportGenerationAgent` via a shared static field
- C) Citations are re-extracted from the Markdown text after the report is generated
- D) Citations are stored in a database between agent calls

**Answer: A**

> `WebResearchAgent` and `DocumentAnalysisAgent` each return an `AgentResult` containing their citations. These are added to `CoordinatorAgent.gathered`. When `SynthesisAgent.execute(context)` is called, it flatMaps all `AgentResult.citations()` from the context into one list on its own `AgentResult`. `ReportGenerationAgent` then receives this merged list and formats the References section.

---

### Q18 — Coordinator Tool Dispatch

In `CoordinatorAgent.dispatchTool()`, the method uses a `switch` on `toolName` (a `String`). What is a key architectural risk of this pattern at scale?

- A) String comparison is slower than enum comparison at runtime
- B) Adding a new tool requires modifying `dispatchTool()` in addition to adding the `Tool` definition — the dispatch table and tool registry can drift out of sync
- C) Switch statements cannot handle more than 4 cases
- D) The tool name is case-sensitive and Claude may not always match the exact casing

**Answer: B**

> The Open/Closed Principle risk: as the number of tools grows, `dispatchTool()` must be manually kept in sync with the tool definitions in `coordinate()`. A more scalable pattern registers tool handlers in a `Map<String, Function<Map, String>>` so adding a new tool in one place registers it automatically.

---

### Q19 — SDK Client Instantiation

Each subagent creates its own `AnthropicOkHttpClient.fromEnv()` instance. In a production system, what is the recommended change?

- A) Use `AnthropicOkHttpClient.builder().apiKey(key).build()` instead of `fromEnv()`
- B) Construct a single shared client and inject it into each agent — HTTP clients maintain connection pools that are expensive to recreate
- C) Use the async client `AnthropicOkHttpClientAsync` for all subagent calls to allow parallel execution
- D) Do not share clients across threads; each agent must have its own

**Answer: B**

> `OkHttpClient` (which underlies `AnthropicOkHttpClient`) maintains a thread-safe connection pool, DNS cache, and TLS session cache. Creating a new instance per agent call wastes these resources and adds startup latency. The production pattern is to construct one client and inject it via constructor, which also makes agents easier to test with a mocked client.

---

### Q20 — Agentic Loop Termination Guarantee

In the current implementation, the coordinator's tool-use loop runs `while (true)`. What is the most important safeguard a Claude Certified Architect should add to prevent an infinite loop in production?

- A) Set `toolChoice` to `ToolChoiceNone` after 3 iterations
- B) Add a loop counter with a maximum iteration limit (e.g., 20 turns) and break with an error if exceeded — then surface the partial result
- C) Use `Thread.sleep(1000)` between iterations to give Claude time to decide to stop
- D) Check that `gathered.size() >= 4` before each iteration and force-break if true

**Answer: B**

> A maximum iteration guard is the standard safeguard for agentic loops. Without it, a model that repeatedly calls tools (due to tool errors, prompt ambiguity, or unexpected behavior) could run indefinitely, exhausting the API budget. The guard should be a configurable constant (e.g., `MAX_TURNS = 20`), and on breach it should return whatever partial result exists rather than throwing, so the caller receives usable output.

---

## Answer Key

| Q | Answer | Domain |
|---|--------|--------|
| 1 | C | Tool-use loop |
| 2 | B | Stop reason handling |
| 3 | B | Conversation history |
| 4 | C | SDK internals |
| 5 | C | Tool result injection |
| 6 | B | Orchestration patterns |
| 7 | C | Dependency design |
| 8 | B | State accumulation |
| 9 | B | Agent contracts |
| 10 | B | Model selection |
| 11 | A | Token budgeting |
| 12 | B | Model selection |
| 13 | B | Safety / fail-fast |
| 14 | B | Error handling |
| 15 | A | Production readiness |
| 16 | B | Data modeling |
| 17 | A | Citation propagation |
| 18 | B | Scalability risk |
| 19 | B | SDK best practices |
| 20 | B | Loop safety |

---

## Score Interpretation

| Score | Result | Guidance |
|-------|--------|----------|
| 18–20 | Distinction | Strong architect-level understanding |
| 16–17 | Pass | Ready for architect certification |
| 13–15 | Near pass | Review domains with missed questions |
| ≤12 | Needs study | Focus on tool-use loop mechanics and agent patterns |

---

## Further Study Resources

- [Anthropic Tool Use Documentation](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/overview)
- [Anthropic Java SDK GitHub](https://github.com/anthropics/anthropic-sdk-java)
- [Building Effective Agents — Anthropic Research](https://www.anthropic.com/research/building-effective-agents)
- [Agentic Loop Patterns — Claude Docs](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/implement-tool-use)
- Source code: `src/main/java/org/example/agents/CoordinatorAgent.java` (primary exam artifact)
