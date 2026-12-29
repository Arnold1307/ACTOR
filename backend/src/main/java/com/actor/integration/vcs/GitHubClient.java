package com.actor.integration.vcs;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Component
public class GitHubClient implements VcsClient {

    private static final Logger log = LoggerFactory.getLogger(GitHubClient.class);
    private static final OkHttpClient httpClient = new OkHttpClient();

    private final String apiBase;
    private final String token;

    public GitHubClient() {
        this("https://api.github.com", null);
    }

    GitHubClient(String apiBase, String token) {
        this.apiBase = apiBase;
        this.token = token;
    }

    /** A client of its own for this token. The Spring bean is shared, so it must never hold one. */
    public GitHubClient withToken(String token) {
        return new GitHubClient(apiBase, token);
    }

    @Override
    public void createBranch(String repoUrl, String branchName, String fromBranch) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        String ref = fromBranch != null ? fromBranch : "main";

        try {
            String sha = getRefSha(ownerRepo, ref);

            JSONObject body = new JSONObject();
            body.put("ref", "refs/heads/" + branchName);
            body.put("sha", sha);

            Request request = new Request.Builder()
                    .url(apiBase + "/repos/" + ownerRepo + "/git/refs")
                    .addHeader("Authorization", "token " + token)
                    .addHeader("Accept", "application/vnd.github.v3+json")
                    .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful() && response.code() != 422) {
                    throw new RuntimeException("Failed to create branch: " + response.code());
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("GitHub API call failed", e);
        }
    }

    @Override
    public void pushFiles(String repoUrl, String branchName, List<FileContent> files, String commitMessage) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        try {
            String baseSha = getRefSha(ownerRepo, branchName);
            String baseTreeSha = getCommitTreeSha(ownerRepo, baseSha);

            JSONArray treeEntries = new JSONArray();
            for (FileContent file : files) {
                JSONObject entry = new JSONObject();
                entry.put("path", file.path());
                entry.put("mode", "100644");
                entry.put("type", "blob");
                entry.put("content", file.content());
                treeEntries.put(entry);
            }

            String treeSha = createTree(ownerRepo, baseTreeSha, treeEntries);
            String commitSha = createCommit(ownerRepo, commitMessage, treeSha, baseSha);
            updateRef(ownerRepo, branchName, commitSha);
        } catch (IOException e) {
            throw new RuntimeException("GitHub push files failed", e);
        }
    }

    @Override
    public String createPullRequest(
            String repoUrl,
            String branch,
            String title,
            String body,
            String baseBranch
    ) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        JSONObject prBody = new JSONObject();
        prBody.put("title", title);
        prBody.put("body", body);
        prBody.put("head", branch);
        prBody.put("base", baseBranch);

        Request request = new Request.Builder()
                .url(apiBase + "/repos/" + ownerRepo + "/pulls")
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github.v3+json")
                .post(RequestBody.create(prBody.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitHub konnte den Pull Request nicht erstellen (HTTP "
                        + response.code() + ").");
            }
            if (response.body() == null) {
                throw new IllegalStateException("GitHub lieferte eine leere Pull-Request-Antwort.");
            }
            return new JSONObject(response.body().string()).getString("html_url");
        } catch (IOException e) {
            throw new IllegalStateException("GitHub-Pull-Request konnte nicht erstellt werden.", e);
        }
    }

    public List<GitHubWorkflowRun> listWorkflowRuns(String repoUrl, String workflowFile) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        String encodedWorkflow = URLEncoder.encode(workflowFile, StandardCharsets.UTF_8);
        Request request = new Request.Builder()
                .url(apiBase + "/repos/" + ownerRepo + "/actions/workflows/" + encodedWorkflow + "/runs?per_page=10")
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitHub konnte Workflow-Läufe nicht lesen (HTTP "
                        + response.code() + ").");
            }
            if (response.body() == null) {
                throw new IllegalStateException("GitHub lieferte eine leere Workflow-Lauf-Antwort.");
            }
            JSONArray runs = new JSONObject(response.body().string()).optJSONArray("workflow_runs");
            if (runs == null) {
                throw new IllegalStateException("GitHub lieferte keine Workflow-Laufliste.");
            }
            List<GitHubWorkflowRun> result = new ArrayList<>();
            for (int i = 0; i < runs.length(); i++) {
                JSONObject run = runs.getJSONObject(i);
                String startedAt = run.optString("run_started_at", null);
                String completedAt = run.optString("updated_at", null);
                Long durationMs = durationMs(startedAt, completedAt, run.optString("status", ""));
                result.add(new GitHubWorkflowRun(
                        run.getLong("id"),
                        run.optString("display_title", run.optString("name", "Workflow-Lauf")),
                        run.optString("status", "unknown"),
                        run.isNull("conclusion") ? null : run.optString("conclusion", null),
                        run.optString("event", "unknown"),
                        run.optString("head_branch", ""),
                        run.optString("head_sha", ""),
                        run.optString("html_url", ""),
                        run.optString("created_at", ""),
                        durationMs
                ));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("GitHub-Workflow-Läufe konnten nicht gelesen werden.", e);
        }
    }

    public List<GitHubWorkflowJob> listWorkflowRunJobs(String repoUrl, long runId) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        Request request = new Request.Builder()
                .url(apiBase + "/repos/" + ownerRepo + "/actions/runs/" + runId + "/jobs?per_page=100")
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitHub konnte Workflow-Jobs nicht lesen (HTTP "
                        + response.code() + ").");
            }
            if (response.body() == null) {
                throw new IllegalStateException("GitHub lieferte eine leere Workflow-Job-Antwort.");
            }

            JSONArray jobs = new JSONObject(response.body().string()).optJSONArray("jobs");
            if (jobs == null) {
                throw new IllegalStateException("GitHub lieferte keine Workflow-Jobliste.");
            }
            List<GitHubWorkflowJob> result = new ArrayList<>();
            for (int i = 0; i < jobs.length(); i++) {
                JSONObject job = jobs.getJSONObject(i);
                JSONArray steps = job.optJSONArray("steps");
                List<GitHubWorkflowStep> jobSteps = new ArrayList<>();
                if (steps != null) {
                    for (int j = 0; j < steps.length(); j++) {
                        JSONObject step = steps.getJSONObject(j);
                        jobSteps.add(new GitHubWorkflowStep(
                                step.optInt("number"),
                                step.optString("name", "Step"),
                                step.optString("status", "unknown"),
                                step.isNull("conclusion") ? null : step.optString("conclusion", null),
                                durationMs(
                                        step.optString("started_at", null),
                                        step.optString("completed_at", null),
                                        step.optString("status", "")
                                )
                        ));
                    }
                }
                result.add(new GitHubWorkflowJob(
                        job.getLong("id"),
                        job.optString("name", "Workflow-Job"),
                        job.optString("status", "unknown"),
                        job.isNull("conclusion") ? null : job.optString("conclusion", null),
                        durationMs(
                                job.optString("started_at", null),
                                job.optString("completed_at", null),
                                job.optString("status", "")
                        ),
                        jobSteps
                ));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("GitHub-Workflow-Jobs konnten nicht gelesen werden.", e);
        }
    }

    private Long durationMs(String startedAt, String completedAt, String status) {
        if (!"completed".equals(status) || startedAt == null || startedAt.isBlank()
                || completedAt == null || completedAt.isBlank()) {
            return null;
        }
        try {
            return Math.max(0, Instant.parse(completedAt).toEpochMilli() - Instant.parse(startedAt).toEpochMilli());
        } catch (RuntimeException e) {
            log.debug("Could not parse GitHub workflow run timestamps");
            return null;
        }
    }

    @Override
    public boolean testConnection(String repoUrl, String token) {
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/user")
                    .addHeader("Authorization", "token " + token)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                return response.isSuccessful();
            }
        } catch (IOException e) {
            return false;
        }
    }

    private String getRefSha(String ownerRepo, String ref) throws IOException {
        return call("Branch " + ref + " lesen", git(ownerRepo, "/ref/heads/" + ref).build())
                .getJSONObject("object").getString("sha");
    }

    private String getCommitTreeSha(String ownerRepo, String commitSha) throws IOException {
        return call("Commit lesen", git(ownerRepo, "/commits/" + commitSha).build())
                .getJSONObject("tree").getString("sha");
    }

    private String createTree(String ownerRepo, String baseTree, JSONArray entries) throws IOException {
        JSONObject body = new JSONObject();
        body.put("base_tree", baseTree);
        body.put("tree", entries);
        return call("Dateien anlegen", git(ownerRepo, "/trees").post(json(body)).build()).getString("sha");
    }

    private String createCommit(String ownerRepo, String message, String treeSha, String parentSha) throws IOException {
        JSONObject body = new JSONObject();
        body.put("message", message);
        body.put("tree", treeSha);
        body.put("parents", new JSONArray().put(parentSha));
        return call("Commit anlegen", git(ownerRepo, "/commits").post(json(body)).build()).getString("sha");
    }

    private Request.Builder git(String ownerRepo, String path) {
        return new Request.Builder()
                .url(apiBase + "/repos/" + ownerRepo + "/git" + path)
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github+json");
    }

    private static RequestBody json(JSONObject body) {
        return RequestBody.create(body.toString(), MediaType.parse("application/json"));
    }

    private JSONObject call(String step, Request request) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body().string();
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitHub: " + step + " fehlgeschlagen (HTTP " + response.code() + ")"
                        + reason(body));
            }
            return new JSONObject(body);
        }
    }

    private static String reason(String body) {
        try {
            String message = new JSONObject(body).optString("message", "");
            return message.isBlank() ? "" : ": " + message;
        } catch (JSONException e) {
            return "";
        }
    }

    private void updateRef(String ownerRepo, String branch, String commitSha) throws IOException {
        JSONObject body = new JSONObject();
        body.put("sha", commitSha);
        body.put("force", false);

        Request request = new Request.Builder()
                .url(apiBase + "/repos/" + ownerRepo + "/git/refs/heads/" + branch)
                .addHeader("Authorization", "token " + token)
                .patch(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                .build();
        call("Branch " + branch + " aktualisieren", request);
    }

    @Override
    public String getDefaultBranch(String repoUrl) {
        Request request = new Request.Builder()
                .url(apiBase + "/repos/" + extractOwnerRepo(repoUrl))
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github+json")
                .build();
        try {
            return call("Standard-Branch lesen", request).getString("default_branch");
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("GitHub: Standard-Branch konnte nicht gelesen werden.", e);
        }
    }

    @Override
    public String readFile(String repoUrl, String branch, String filePath) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        String url = apiBase + "/repos/" + ownerRepo + "/contents/" + filePath + "?ref=" + branch;
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github.v3+json")
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) return null;
            JSONObject json = new JSONObject(response.body().string());
            String encoding = json.optString("encoding", "");
            String content = json.optString("content", "");
            if ("base64".equals(encoding)) {
                return new String(Base64.getMimeDecoder().decode(content), java.nio.charset.StandardCharsets.UTF_8);
            }
            return content;
        } catch (Exception e) {
            log.debug("Could not read file {} from GitHub: {}", filePath, e.getMessage());
            return null;
        }
    }

    @Override
    public List<String> listFiles(String repoUrl, String branch, String dirPath) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        String url = apiBase + "/repos/" + ownerRepo + "/contents/" + dirPath + "?ref=" + branch;
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github.v3+json")
                .build();
        List<String> paths = new ArrayList<>();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) return paths;
            String body = response.body().string();
            if (body.trim().startsWith("[")) {
                JSONArray arr = new JSONArray(body);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject entry = arr.getJSONObject(i);
                    if ("file".equals(entry.optString("type"))) {
                        paths.add(entry.getString("path"));
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Could not list files in {} from GitHub: {}", dirPath, e.getMessage());
        }
        return paths;
    }

    @Override
    public List<String> listBranches(String repoUrl) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/repos/" + ownerRepo + "/branches?per_page=100")
                    .addHeader("Authorization", "token " + token)
                    .addHeader("Accept", "application/vnd.github.v3+json")
                    .build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new RuntimeException("GitHub branches API failed: " + response.code());
                }
                String bodyStr = response.body() != null ? response.body().string() : "[]";
                JSONArray arr = new JSONArray(bodyStr);
                List<String> branches = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    branches.add(arr.getJSONObject(i).getString("name"));
                }
                return branches;
            }
        } catch (IOException e) {
            throw new RuntimeException("GitHub API call failed", e);
        }
    }

    @Override
    public PrInfo getPullRequestInfo(String repoUrl, int prNumber) {
        String ownerRepo = extractOwnerRepo(repoUrl);
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/repos/" + ownerRepo + "/pulls/" + prNumber)
                    .addHeader("Authorization", "token " + token)
                    .addHeader("Accept", "application/vnd.github.v3+json")
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) return new PrInfo("OPEN", null, null, null);
                JSONObject pr = new JSONObject(response.body().string());
                String state = pr.getString("state");
                boolean merged = pr.optBoolean("merged", false);
                String status = merged ? "MERGED" : "closed".equals(state) ? "CLOSED" : "OPEN";
                Instant mergedAt = merged && !pr.isNull("merged_at")
                        ? Instant.parse(pr.getString("merged_at")) : null;
                String pipeline = getPipelineStatus(ownerRepo, pr.getJSONObject("head").getString("sha"));
                return new PrInfo(status, pipeline, null, mergedAt);
            }
        } catch (IOException e) {
            log.debug("GitHub PR info failed: {}", e.getMessage());
            return new PrInfo("OPEN", null, null, null);
        }
    }

    private String getPipelineStatus(String ownerRepo, String headSha) {
        if (headSha == null || headSha.isBlank()) return null;
        try {
            Request req = new Request.Builder()
                    .url(apiBase + "/repos/" + ownerRepo + "/commits/" + headSha + "/check-runs")
                    .addHeader("Authorization", "token " + token)
                    .addHeader("Accept", "application/vnd.github.v3+json")
                    .build();
            try (Response resp = httpClient.newCall(req).execute()) {
                if (!resp.isSuccessful()) return null;
                JSONObject json = new JSONObject(resp.body().string());
                JSONArray runs = json.optJSONArray("check_runs");
                if (runs == null || runs.length() == 0) return null;
                boolean anyFailed = false, anyRunning = false, allSuccess = true;
                for (int i = 0; i < runs.length(); i++) {
                    String conclusion = runs.getJSONObject(i).optString("conclusion", "");
                    String runStatus = runs.getJSONObject(i).optString("status", "");
                    if ("failure".equals(conclusion)) { anyFailed = true; allSuccess = false; }
                    if ("in_progress".equals(runStatus) || "queued".equals(runStatus)) { anyRunning = true; allSuccess = false; }
                    if (!"success".equals(conclusion) && !"skipped".equals(conclusion)) allSuccess = false;
                }
                if (anyFailed) return "FAILED";
                if (anyRunning) return "RUNNING";
                if (allSuccess) return "SUCCESS";
            }
        } catch (Exception e) {
            log.debug("Pipeline status check failed: {}", e.getMessage());
        }
        return null;
    }

    static String extractOwnerRepo(String repoUrl) {
        String cleaned = repoUrl.replaceAll("/+$", "").replaceAll("\\.git$", "");
        String[] parts = cleaned.split("/");
        return parts[parts.length - 2] + "/" + parts[parts.length - 1];
    }
}
