package com.actor.work.review;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record HandoffSourceDto(
        String system,
        String project,
        @JsonProperty("commit_sha")
        @JsonAlias({"commitSha", "sha"})
        String commitSha,
        @JsonProperty("merge_request_iid")
        @JsonAlias({"mergeRequestIid", "mr_iid", "pr_number"})
        String mergeRequestIid,
        @JsonProperty("task_id")
        @JsonAlias({"taskId", "task"})
        String taskId,
        // Optional: Merge-Commit des Ziel-Branches (agent-handoff.schema.json, source.merge_commit)
        @JsonProperty("merge_commit")
        @JsonAlias({"mergeCommit"})
        String mergeCommit
) {
    public HandoffSourceDto(String system, String project, String commitSha, String mergeRequestIid, String taskId) {
        this(system, project, commitSha, mergeRequestIid, taskId, null);
    }
}
