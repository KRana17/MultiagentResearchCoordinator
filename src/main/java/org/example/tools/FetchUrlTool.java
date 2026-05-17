package org.example.tools;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// Simulated URL fetcher — returns hardcoded page content for demo purposes
@JsonClassDescription("Fetch the full content of a web page at the given URL")
public class FetchUrlTool {

    @JsonPropertyDescription("The URL of the page to fetch")
    public String url;

    public String execute() {
        return """
            Page content from: %s

            Abstract: This document provides detailed information on the topic. The methodology employed involved systematic review of peer-reviewed literature published between 2020 and 2024.

            Key findings:
            - Finding 1: Substantial improvements have been observed in core metrics, with performance gains of up to 60%%.
            - Finding 2: Cross-domain applications have expanded significantly, reaching sectors including healthcare, finance, and logistics.
            - Finding 3: Ethical considerations remain an active area of research, with regulatory frameworks being developed internationally.

            Conclusion: The field continues to advance rapidly. Collaboration between academia, industry, and government will be essential for responsible development.

            References:
            [1] Smith, J. et al. (2023). Advances in the field. Journal of Research, 45(2), 112-130.
            [2] Lee, K. & Patel, R. (2024). Cross-domain applications. Tech Review, 12(1), 55-78.
            """.formatted(url);
    }
}
