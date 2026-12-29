package com.actor.work.review;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentHandoffDto(
        @JsonProperty("handoff_version")
        @JsonAlias({"handoffVersion", "version"})
        Integer handoffVersion,

        HandoffSourceDto source,
        HandoffReportDto report,
        HandoffDeliveryDto delivery,

        // Direct findings fallback if sent without wrapping report
        List<ReviewFindingDto> findings,

        @JsonProperty("handoff_id")
        @JsonAlias({"handoffId"})
        String handoffId
) {
    public List<ReviewFindingDto> allFindings() {
        if (report != null && report.findings() != null && !report.findings().isEmpty()) {
            return report.findings();
        }
        if (findings != null) {
            return findings;
        }
        return List.of();
    }
}
