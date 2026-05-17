package org.example.tools;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

// Simulated document parser — returns hardcoded parsed sections for demo purposes
@JsonClassDescription("Parse a document at the given file path and extract its structured content")
public class ParseDocumentTool {

    @JsonPropertyDescription("The file path or identifier of the document to parse")
    public String documentPath;

    @JsonPropertyDescription("Optional: specific section or topic to focus on within the document")
    public String focusTopic;

    public String execute() {
        String focus = (focusTopic != null && !focusTopic.isBlank()) ? focusTopic : "general content";
        return """
            Parsed document: %s
            Focus: %s

            Section 1 - Executive Summary:
            The document presents a thorough analysis of current trends, challenges, and opportunities. Key stakeholders across multiple domains have contributed to the findings.

            Section 2 - Methodology:
            A mixed-methods approach was employed, combining quantitative data analysis with qualitative expert interviews. Sample size: n=240 across 12 countries.

            Section 3 - Results (related to %s):
            Data indicates a statistically significant correlation (p<0.01) between adoption of new methodologies and improved outcomes. Variance explained: 68%%.

            Section 4 - Discussion:
            Findings align with prior literature while extending understanding in novel directions. Limitations include geographic concentration of sample.

            Document metadata:
              Authors: Research Team Alpha
              Published: 2024-03
              DOI: 10.1234/example.2024.001
            """.formatted(documentPath, focus, focus);
    }
}
