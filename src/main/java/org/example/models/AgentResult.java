package org.example.models;

import java.util.List;

public record AgentResult(String agentName, String content, List<Citation> citations) {}
