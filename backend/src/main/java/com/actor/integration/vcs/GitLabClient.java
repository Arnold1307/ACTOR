package com.actor.integration.vcs;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class GitLabClient implements VcsClient {

    private static final Logger log = LoggerFactory.getLogger(GitLabClient.class);

    private static final OkHttpClient httpClient = new OkHttpClient();

    private final String apiBase;
    private final String token;

    @Autowired
    public GitLabClient(@Value("${actor.vcs.gitlab-api-url:https://gitlab.com/api/v4}") String apiBase) {
        this(apiBase, null);
    }

    GitLabClient(String apiBase, String token) {
        this.apiBase = apiBase;
        this.token = token;
    }

    /** A client of its own for this token. The Spring bean is shared, so it must never hold one. */
    public GitLabClient withToken(String token) {
        return new GitLabClient(apiBase, token);
    }

    @Override
    public void createBranch(String repoUrl, String branchName, String fromBranch) {
        String projectId = extractProjectId(repoUrl);
        String ref = fromBranch != null ? fromBranch : "main";

        try {
            JSONObject body = new JSONObject();
            body.put("branch", branchName);
            body.put("ref", ref);

            Request request = new Request.Builder()
                    .url(apiBase + "/projects/" + projectId + "/repository/branches")
                    .addHeader("PRIVATE-TOKEN", token)
                    .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful() && response.code() != 400) {
                    throw new RuntimeException("Failed to create branch: " + response.code());
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("GitLab API call failed", e);
        }
    }

    @Override
    public void pushFiles(String repoUrl, String branchName, List<FileContent> files, String commitMessage) {
        String projectId = extractProjectId(repoUrl);

        try {
            JSONArray actions = new JSONArray();
            for (FileContent file : files) {
                JSONObject action = new JSONObject();
                // GitLab rejects the whole commit if the action does not match the state of the branch.
                action.put("action", exists(projectId, branchName, file.path()) ? "update" : "create");
                action.put("file_path", file.path());
                action.put("content", file.content());
                actions.put(action);
            }

            JSONObject body = new JSONObject();
            body.put("branch", branchName);
            body.put("commit_message", commitMessage);
            body.put("actions", actions);

            Request request = new Request.Builder()
                    .url(apiBase + "/projects/" + projectId + "/repository/commits")
                    .addHeader("PRIVATE-TOKEN", token)
                    .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IllegalStateException("GitLab konnte die Dateien nicht übernehmen (HTTP "
                            + response.code() + ").");
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("GitLab API call failed", e);
        }
    }

    private boolean exists(String projectId, String branch, String path) throws IOException {
        Request request = new Request.Builder()
                .url(fileUrl(projectId, path) + "?ref=" + URLEncoder.encode(branch, StandardCharsets.UTF_8))
                .addHeader("PRIVATE-TOKEN", token)
                .head()
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful() && response.code() != 404) {
                throw new IllegalStateException("GitLab konnte " + path + " nicht prüfen (HTTP "
                        + response.code() + ").");
            }
            return response.isSuccessful();
        }
    }

    private String fileUrl(String projectId, String path) {
        // URLEncoder writes a space as '+', which is a literal plus inside a path.
        return apiBase + "/projects/" + projectId + "/repository/files/"
                + URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public String createPullRequest(String repoUrl, String branch, String title, String body, String baseBranch) {
        JSONObject mrBody = new JSONObject();
        mrBody.put("title", title);
        mrBody.put("description", body);
        mrBody.put("source_branch", branch);
        mrBody.put("target_branch", baseBranch);

        Request request = new Request.Builder()
                .url(apiBase + "/projects/" + extractProjectId(repoUrl) + "/merge_requests")
                .addHeader("PRIVATE-TOKEN", token)
                .post(RequestBody.create(mrBody.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitLab konnte den Merge Request nicht erstellen (HTTP "
                        + response.code() + ").");
            }
            return new JSONObject(response.body().string()).getString("web_url");
        } catch (IOException e) {
            throw new IllegalStateException("GitLab-Merge-Request konnte nicht erstellt werden.", e);
        }
    }

    @Override
    public boolean testConnection(String repoUrl, String token) {
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/user")
                    .addHeader("PRIVATE-TOKEN", token)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                return response.isSuccessful();
            }
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String readFile(String repoUrl, String branch, String filePath) {
        String projectId = extractProjectId(repoUrl);
        String url = fileUrl(projectId, filePath) + "/raw?ref=" + branch;
        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", token)
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) return null;
            return response.body().string();
        } catch (Exception e) {
            log.debug("Could not read file {} from GitLab: {}", filePath, e.getMessage());
            return null;
        }
    }

    @Override
    public List<String> listFiles(String repoUrl, String branch, String dirPath) {
        String projectId = extractProjectId(repoUrl);
        String url = apiBase + "/projects/" + projectId + "/repository/tree?path="
                + URLEncoder.encode(dirPath, StandardCharsets.UTF_8) + "&ref=" + branch + "&per_page=100";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("PRIVATE-TOKEN", token)
                .build();
        List<String> paths = new ArrayList<>();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) return paths;
            JSONArray arr = new JSONArray(response.body().string());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject entry = arr.getJSONObject(i);
                if ("blob".equals(entry.optString("type"))) {
                    paths.add(entry.getString("path"));
                }
            }
        } catch (Exception e) {
            log.debug("Could not list files in {} from GitLab: {}", dirPath, e.getMessage());
        }
        return paths;
    }

    @Override
    public String getDefaultBranch(String repoUrl) {
        Request request = new Request.Builder()
                .url(apiBase + "/projects/" + extractProjectId(repoUrl))
                .addHeader("PRIVATE-TOKEN", token)
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException("GitLab konnte den Standard-Branch nicht nennen (HTTP "
                        + response.code() + ").");
            }
            return new JSONObject(response.body().string()).getString("default_branch");
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("GitLab: Standard-Branch konnte nicht gelesen werden.", e);
        }
    }

    @Override
    public List<String> listBranches(String repoUrl) {
        String projectId = extractProjectId(repoUrl);
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/projects/" + projectId + "/repository/branches?per_page=100")
                    .addHeader("PRIVATE-TOKEN", token)
                    .build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new RuntimeException("GitLab branches API failed: " + response.code());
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
            throw new RuntimeException("GitLab API call failed", e);
        }
    }

    @Override
    public PrInfo getPullRequestInfo(String repoUrl, int prNumber) {
        String projectId = extractProjectId(repoUrl);
        try {
            Request request = new Request.Builder()
                    .url(apiBase + "/projects/" + projectId + "/merge_requests/" + prNumber)
                    .addHeader("PRIVATE-TOKEN", token)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) return new PrInfo("OPEN", null, null, null);
                JSONObject mr = new JSONObject(response.body().string());

                String glState = mr.optString("state", "opened");
                String status = switch (glState) {
                    case "merged" -> "MERGED";
                    case "closed" -> "CLOSED";
                    default -> "OPEN";
                };

                Instant mergedAt = null;
                if ("merged".equals(glState) && !mr.isNull("merged_at")) {
                    mergedAt = Instant.parse(mr.getString("merged_at"));
                }

                String branchName = mr.optString("source_branch", null);
                String pipeline = branchName != null ? getPipelineStatus(projectId, branchName) : null;

                return new PrInfo(status, pipeline, null, mergedAt);
            }
        } catch (IOException e) {
            log.debug("GitLab MR info failed: {}", e.getMessage());
            return new PrInfo("OPEN", null, null, null);
        }
    }

    private String getPipelineStatus(String projectId, String branch) {
        try {
            String url = apiBase + "/projects/" + projectId + "/pipelines?ref="
                    + URLEncoder.encode(branch, StandardCharsets.UTF_8) + "&per_page=1&order_by=id&sort=desc";
            Request request = new Request.Builder()
                    .url(url)
                    .addHeader("PRIVATE-TOKEN", token)
                    .build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) return null;
                JSONArray arr = new JSONArray(response.body().string());
                if (arr.length() == 0) return null;
                String glStatus = arr.getJSONObject(0).optString("status", "");
                return switch (glStatus) {
                    case "success" -> "SUCCESS";
                    case "failed", "canceled" -> "FAILED";
                    case "running" -> "RUNNING";
                    case "pending", "created", "waiting_for_resource", "preparing" -> "PENDING";
                    default -> null;
                };
            }
        } catch (Exception e) {
            log.debug("GitLab pipeline status failed: {}", e.getMessage());
            return null;
        }
    }

    private String extractProjectId(String repoUrl) {
        String cleaned = repoUrl.replaceAll("/+$", "").replaceAll("\\.git$", "");
        if (cleaned.contains("//")) {
            String path = cleaned.substring(cleaned.indexOf("//") + 2);
            if (path.contains("/")) {
                path = path.substring(path.indexOf("/") + 1);
            }
            return URLEncoder.encode(path, StandardCharsets.UTF_8);
        }
        return cleaned;
    }
}
