package com.actor.work.review;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record HandoffReportDto(
        @JsonProperty("schema_version")
        @JsonAlias("schemaVersion")
        Integer schemaVersion,
        String project,
        @JsonProperty("commit_sha")
        @JsonAlias({"commitSha", "sha"})
        String commitSha,
        @JsonProperty("rule_version")
        @JsonAlias("ruleVersion")
        String ruleVersion,
        List<ReviewFindingDto> findings
) {}
