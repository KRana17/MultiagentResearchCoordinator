package org.example.tools;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// Simulated web search — returns hardcoded results for demo purposes
@JsonClassDescription("Search the web for information on a given query and return relevant snippets with URLs")
public class SearchWebTool {

    @JsonPropertyDescription("The search query string")
    public String query;

    public String execute() {
        return """
            Search results for: "%s"

            1. Title: Overview of %s
               URL: https://example.com/overview
               Snippet: This comprehensive overview covers the key aspects of %s, including recent developments and future implications.

            2. Title: Recent Advances in %s
               URL: https://research.example.org/advances
               Snippet: Researchers have made significant breakthroughs in %s, particularly in efficiency and scalability.

            3. Title: %s: A Deep Dive
               URL: https://journal.example.edu/deep-dive
               Snippet: An in-depth analysis reveals that %s has transformed multiple industries, with adoption rates increasing 40%% year-over-year.
            """.formatted(query, query, query, query, query, query, query);
    }
}
