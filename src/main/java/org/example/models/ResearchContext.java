package org.example.models;

import java.util.List;

public record ResearchContext(String topic, List<AgentResult> results) {}
