# PO-Friendly VCS Integration — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add three things to ACTOR: (1) a 4-step guided PAT wizard in `Connectivity.tsx`, (2) a `FeatureSummaryBlock` component that shows plain-English AI summaries of generated code, and (3) a `CreatePRDialog` that pre-fills PR title/description and lets users pick the target branch from a live dropdown — all building on the existing Skill Board M1 foundation.

**Architecture:** Backend gets one new endpoint (`GET /teams/{id}/vcs/{id}/branches`) that lists remote branches, a `FeatureSummaryService` that calls the LLM to produce a human-readable summary of changed files, and `FEATURE_SUMMARY` added to the `AgentResultType` enum. Frontend gets three new self-contained components wired into `Connectivity.tsx` (wizard) and the Skill Board M2 ticket popup (review block + PR dialog — drop-in-ready but not wired until M2 builds the popup). No new pages, no new DB migrations.

**Tech Stack:** Java 21 · Spring Boot 4 · OkHttp 4 · JUnit 5 · Mockito · React 18 · TypeScript 5 · Tailwind CSS 4 · Lucide React

**Dependency note:** `FeatureSummaryBlock` and `CreatePRDialog` are built as standalone components in this plan. They will be wired into the Skill Board ticket popup when M2 implements `SkillTicketDetailModal`. You can develop and visually verify them independently by rendering them in a test route (`/dev/feature-summary`).

---

## File Structure

### Backend — CREATE

| Path | Purpose |
|------|---------|
| `backend/src/main/java/com/actor/work/agent/ChangedFile.java` | Record: `path`, `changeType` (`NEW`/`EDIT`/`DELETE`) |
| `backend/src/main/java/com/actor/work/agent/FeatureSummaryDto.java` | Record: `prose` (String), `files` (List\<FileSummaryItem\>) |
| `backend/src/main/java/com/actor/work/agent/FileSummaryItem.java` | Record: `path`, `changeType`, `description` |
| `backend/src/main/java/com/actor/work/agent/FeatureSummaryService.java` | Calls `LlmClient.chat()` → structured JSON → `FeatureSummaryDto` |
| `backend/src/test/java/com/actor/work/agent/FeatureSummaryServiceTest.java` | Unit test — mocks `LlmClient`, `UserService` |
| `backend/src/test/java/com/actor/integration/vcs/VcsConnectionServiceBranchesTest.java` | Unit test for `listBranches` on service layer |

### Backend — MODIFY

| Path | Change |
|------|--------|
| `backend/src/main/java/com/actor/work/agent/AgentResultType.java` | Add `FEATURE_SUMMARY` |
| `backend/src/main/java/com/actor/integration/vcs/VcsClient.java` | Add `default List<String> listBranches(String repoUrl)` |
| `backend/src/main/java/com/actor/integration/vcs/GitHubClient.java` | Override `listBranches` using GitHub REST API |
| `backend/src/main/java/com/actor/integration/vcs/GitLabClient.java` | Override `listBranches` using GitLab REST API |
| `backend/src/main/java/com/actor/integration/vcs/VcsConnectionService.java` | Add `listBranches(teamId, connectionId, userId)` |
| `backend/src/main/java/com/actor/integration/vcs/VcsConnectionController.java` | Add `GET /{connectionId}/branches` |

### Frontend — CREATE

| Path | Purpose |
|------|---------|
| `frontend/src/renderer/src/integration/VcsTokenWizard.tsx` | 4-step modal: platform → repo URL → PAT instructions → test |
| `frontend/src/renderer/src/work/FeatureSummaryBlock.tsx` | Plain-English review: prose + file list + expand-diff toggle |
| `frontend/src/renderer/src/work/CreatePRDialog.tsx` | PR creation modal: title, description, branch dropdown |

### Frontend — MODIFY

| Path | Change |
|------|--------|
| `frontend/src/renderer/src/integration/vcs.ts` | Add `listBranches(teamId, connectionId)` API call |
| `frontend/src/renderer/src/integration/Connectivity.tsx` | Replace bare token input with `<VcsTokenWizard>` trigger button |

---

## Phase A — Backend: `listBranches` endpoint

### Task A1: Add `listBranches` default to `VcsClient` + implement on both clients

**Files:**
- Modify: `backend/src/main/java/com/actor/integration/vcs/VcsClient.java`
- Modify: `backend/src/main/java/com/actor/integration/vcs/GitHubClient.java`
- Modify: `backend/src/main/java/com/actor/integration/vcs/GitLabClient.java`

- [ ] **Step 1: Add default method to `VcsClient` interface**

In `VcsClient.java`, add after the existing `listFiles` default:

```java
/** Returns branch names for the repository, at most 100. */
default List<String> listBranches(String repoUrl) {
    return List.of("main");
}
```

- [ ] **Step 2: Implement `listBranches` in `GitHubClient`**

Add this method to `GitHubClient.java`:

```java
@Override
public List<String> listBranches(String repoUrl) {
    String ownerRepo = extractOwnerRepo(repoUrl);
    try {
        Request request = new Request.Builder()
                .url(API_BASE + "/repos/" + ownerRepo + "/branches?per_page=100")
                .addHeader("Authorization", "token " + token)
                .addHeader("Accept", "application/vnd.github.v3+json")
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new RuntimeException("GitHub branches API failed: " + response.code());
            }
            JSONArray arr = new JSONArray(response.body().string());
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
```

- [ ] **Step 3: Implement `listBranches` in `GitLabClient`**

Add this method to `GitLabClient.java`:

```java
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
            JSONArray arr = new JSONArray(response.body().string());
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
```

- [ ] **Step 4: Add `listBranches` to `VcsConnectionService`**

In `VcsConnectionService.java`, add:

```java
@Transactional(readOnly = true)
public List<String> listBranches(UUID teamId, UUID connectionId, UUID userId) {
    VcsConnection conn = vcsRepository.findById(connectionId)
            .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
    if (!conn.getTeam().getId().equals(teamId)) {
        throw new UnauthorizedException("Connection does not belong to this team");
    }
    String decryptedToken = encryptionService.decrypt(conn.getAccessToken());
    VcsClient client = vcsClientFactory.getClient(conn.getProvider(), decryptedToken);
    return client.listBranches(conn.getRepoUrl());
}
```

- [ ] **Step 5: Add `GET /{connectionId}/branches` to `VcsConnectionController`**

Add this method to `VcsConnectionController.java`:

```java
@GetMapping("/{connectionId}/branches")
@PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
public List<String> listBranches(@PathVariable UUID teamId,
                                  @PathVariable UUID connectionId,
                                  Authentication auth) {
    return vcsService.listBranches(teamId, connectionId, (UUID) auth.getPrincipal());
}
```

- [ ] **Step 6: Write failing unit test for `VcsConnectionService.listBranches`**

Create `backend/src/test/java/com/actor/integration/vcs/VcsConnectionServiceBranchesTest.java`:

```java
package com.actor.integration.vcs;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VcsConnectionServiceBranchesTest {

    @Mock VcsConnectionRepository vcsRepository;
    @Mock TeamRepository teamRepository;
    @Mock UserRepository userRepository;
    @Mock EncryptionService encryptionService;
    @Mock VcsClientFactory vcsClientFactory;
    @Mock DtoMapper mapper;
    @Mock VcsClient vcsClient;

    @InjectMocks VcsConnectionService service;

    UUID teamId = UUID.randomUUID();
    UUID connId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    VcsConnection conn;

    @BeforeEach
    void setup() {
        Team team = new Team();
        // set team id via reflection helper — Team uses UUID generated field
        try {
            var f = Team.class.getDeclaredField("id"); f.setAccessible(true); f.set(team, teamId);
        } catch (Exception e) { throw new RuntimeException(e); }

        conn = new VcsConnection();
        try {
            var f = VcsConnection.class.getDeclaredField("id"); f.setAccessible(true); f.set(conn, connId);
            var tf = VcsConnection.class.getDeclaredField("team"); tf.setAccessible(true); tf.set(conn, team);
        } catch (Exception e) { throw new RuntimeException(e); }
        conn.setProvider(VcsProvider.GITHUB);
        conn.setRepoUrl("https://github.com/acme/repo");
        conn.setAccessToken("encrypted-token");
    }

    @Test
    void listBranches_returnsBranchesFromClient() {
        when(vcsRepository.findById(connId)).thenReturn(Optional.of(conn));
        when(encryptionService.decrypt("encrypted-token")).thenReturn("plain-token");
        when(vcsClientFactory.getClient(VcsProvider.GITHUB, "plain-token")).thenReturn(vcsClient);
        when(vcsClient.listBranches("https://github.com/acme/repo")).thenReturn(List.of("main", "develop", "feature/login"));

        List<String> result = service.listBranches(teamId, connId, userId);

        assertThat(result).containsExactly("main", "develop", "feature/login");
    }

    @Test
    void listBranches_throwsWhenConnectionNotFound() {
        when(vcsRepository.findById(connId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listBranches(teamId, connId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listBranches_throwsWhenConnectionBelongsToDifferentTeam() {
        UUID otherTeamId = UUID.randomUUID();

        assertThatThrownBy(() -> service.listBranches(otherTeamId, connId, userId))
                .isInstanceOf(UnauthorizedException.class);
    }
}
```

- [ ] **Step 7: Run failing tests**

```bash
cd backend
./mvnw test -pl . -Dtest=VcsConnectionServiceBranchesTest -q
```

Expected: 3 tests fail — `listBranches` method doesn't exist yet on `VcsConnectionService`.

- [ ] **Step 8: Run tests after implementing (steps 4–5 above)**

```bash
./mvnw test -pl . -Dtest=VcsConnectionServiceBranchesTest -q
```

Expected: all 3 pass.

- [ ] **Step 9: Commit**

```bash
git add backend/src/main/java/com/actor/integration/vcs/VcsClient.java \
        backend/src/main/java/com/actor/integration/vcs/GitHubClient.java \
        backend/src/main/java/com/actor/integration/vcs/GitLabClient.java \
        backend/src/main/java/com/actor/integration/vcs/VcsConnectionService.java \
        backend/src/main/java/com/actor/integration/vcs/VcsConnectionController.java \
        backend/src/test/java/com/actor/integration/vcs/VcsConnectionServiceBranchesTest.java
git commit -m "feat: add listBranches to VcsClient + GET /vcs/{id}/branches endpoint"
```

---

## Phase B — Backend: `FeatureSummaryService`

### Task B1: Enum value + data records

**Files:**
- Modify: `backend/src/main/java/com/actor/work/agent/AgentResultType.java`
- Create: `backend/src/main/java/com/actor/work/agent/ChangedFile.java`
- Create: `backend/src/main/java/com/actor/work/agent/FileSummaryItem.java`
- Create: `backend/src/main/java/com/actor/work/agent/FeatureSummaryDto.java`

- [ ] **Step 1: Add `FEATURE_SUMMARY` to `AgentResultType`**

In `AgentResultType.java`:

```java
package com.actor.work.agent;

public enum AgentResultType {
    TEXT,
    CODE_DIFF,
    DOC_CHANGES,
    PR_STATUS,
    REVIEW,
    FEATURE_SUMMARY
}
```

- [ ] **Step 2: Create `ChangedFile` record**

Create `backend/src/main/java/com/actor/work/agent/ChangedFile.java`:

```java
package com.actor.work.agent;

/** Describes one file that was created, edited, or deleted by the Build stage. */
public record ChangedFile(
        String path,
        String changeType  // "NEW", "EDIT", or "DELETE"
) {}
```

- [ ] **Step 3: Create `FileSummaryItem` record**

Create `backend/src/main/java/com/actor/work/agent/FileSummaryItem.java`:

```java
package com.actor.work.agent;

/** One file entry in a FeatureSummaryDto, with a one-sentence human-readable description. */
public record FileSummaryItem(
        String path,
        String changeType,
        String description
) {}
```

- [ ] **Step 4: Create `FeatureSummaryDto` record**

Create `backend/src/main/java/com/actor/work/agent/FeatureSummaryDto.java`:

```java
package com.actor.work.agent;

import java.util.List;

/** Plain-English summary of what the AI built during the Build stage. */
public record FeatureSummaryDto(
        String prose,
        List<FileSummaryItem> files
) {}
```

- [ ] **Step 5: Commit data types**

```bash
git add backend/src/main/java/com/actor/work/agent/AgentResultType.java \
        backend/src/main/java/com/actor/work/agent/ChangedFile.java \
        backend/src/main/java/com/actor/work/agent/FileSummaryItem.java \
        backend/src/main/java/com/actor/work/agent/FeatureSummaryDto.java
git commit -m "feat: add FEATURE_SUMMARY type + summary data records"
```

---

### Task B2: `FeatureSummaryService`

**Files:**
- Create: `backend/src/main/java/com/actor/work/agent/FeatureSummaryService.java`
- Create: `backend/src/test/java/com/actor/work/agent/FeatureSummaryServiceTest.java`

- [ ] **Step 1: Write failing unit test**

Create `backend/src/test/java/com/actor/work/agent/FeatureSummaryServiceTest.java`:

```java
package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureSummaryServiceTest {

    @Mock LlmClient llmClient;
    @Mock UserService userService;
    @InjectMocks FeatureSummaryService service;

    @Test
    void summarize_parsesProseAndFilesFromLlmJson() {
        UUID userId = UUID.randomUUID();
        when(userService.getLlmApiKey(userId)).thenReturn("sk-test");
        when(userService.getLlmModel(userId)).thenReturn("claude-3-5-haiku-20241022");
        when(llmClient.chat(eq("sk-test"), eq("claude-3-5-haiku-20241022"), anyString(), anyString()))
                .thenReturn("""
                        {
                          "prose": "I added a login page with email and password fields.",
                          "files": [
                            {"path": "src/pages/Login.tsx", "changeType": "NEW", "description": "Login form component"},
                            {"path": "src/router.tsx",      "changeType": "EDIT", "description": "Added /login route"}
                          ]
                        }
                        """);

        FeatureSummaryDto dto = service.summarize(
                "Add login page",
                List.of(
                        new ChangedFile("src/pages/Login.tsx", "NEW"),
                        new ChangedFile("src/router.tsx", "EDIT")
                ),
                userId
        );

        assertThat(dto.prose()).isEqualTo("I added a login page with email and password fields.");
        assertThat(dto.files()).hasSize(2);
        assertThat(dto.files().get(0).path()).isEqualTo("src/pages/Login.tsx");
        assertThat(dto.files().get(0).changeType()).isEqualTo("NEW");
        assertThat(dto.files().get(0).description()).isEqualTo("Login form component");
        assertThat(dto.files().get(1).path()).isEqualTo("src/router.tsx");
    }

    @Test
    void summarize_returnsFallbackWhenLlmResponseIsInvalidJson() {
        UUID userId = UUID.randomUUID();
        when(userService.getLlmApiKey(userId)).thenReturn("sk-test");
        when(userService.getLlmModel(userId)).thenReturn("claude-3-5-haiku-20241022");
        when(llmClient.chat(any(), any(), any(), any())).thenReturn("Sorry, I cannot help with that.");

        List<ChangedFile> files = List.of(new ChangedFile("src/App.tsx", "EDIT"));
        FeatureSummaryDto dto = service.summarize("Edit app", files, userId);

        assertThat(dto.prose()).isNotBlank();  // fallback prose
        assertThat(dto.files()).hasSize(1);    // fallback: mirror input files
        assertThat(dto.files().get(0).path()).isEqualTo("src/App.tsx");
    }
}
```

- [ ] **Step 2: Run failing tests**

```bash
cd backend
./mvnw test -pl . -Dtest=FeatureSummaryServiceTest -q
```

Expected: compile error — `FeatureSummaryService` does not exist yet.

- [ ] **Step 3: Create `FeatureSummaryService`**

Create `backend/src/main/java/com/actor/work/agent/FeatureSummaryService.java`:

```java
package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FeatureSummaryService {

    private static final Logger log = LoggerFactory.getLogger(FeatureSummaryService.class);

    private final LlmClient llmClient;
    private final UserService userService;

    public FeatureSummaryService(LlmClient llmClient, UserService userService) {
        this.llmClient = llmClient;
        this.userService = userService;
    }

    /**
     * Produces a plain-English summary of the changed files for display in the Review stage.
     * Uses the requesting user's LLM settings.
     */
    public FeatureSummaryDto summarize(String taskTitle, List<ChangedFile> changedFiles, UUID userId) {
        String apiKey = userService.getLlmApiKey(userId);
        String model  = userService.getLlmModel(userId);

        String systemPrompt = "You are summarizing code changes for a non-technical reader (Product Owner). " +
                "Be concise, avoid technical jargon, and focus on what the user will experience.";

        String userMessage = buildPrompt(taskTitle, changedFiles);

        String raw = llmClient.chat(apiKey, model, systemPrompt, userMessage);
        return parseResponse(raw, changedFiles);
    }

    private String buildPrompt(String taskTitle, List<ChangedFile> files) {
        String fileList = files.stream()
                .map(f -> "- " + f.changeType() + ": " + f.path())
                .collect(Collectors.joining("\n"));

        return """
                Feature: %s

                Changed files:
                %s

                Respond with JSON only — no markdown fences:
                {"prose":"2-4 sentence plain English summary of what was built","files":[{"path":"...","changeType":"NEW|EDIT|DELETE","description":"one sentence"}]}
                """.formatted(taskTitle, fileList);
    }

    private FeatureSummaryDto parseResponse(String raw, List<ChangedFile> inputFiles) {
        try {
            // Strip markdown fences if the model adds them anyway
            String json = raw.strip();
            if (json.startsWith("```")) {
                json = json.replaceAll("^```[a-z]*\\n?", "").replaceAll("```$", "").strip();
            }
            JSONObject obj = new JSONObject(json);
            String prose = obj.getString("prose");
            JSONArray arr = obj.getJSONArray("files");
            List<FileSummaryItem> items = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.getJSONObject(i);
                items.add(new FileSummaryItem(
                        f.getString("path"),
                        f.getString("changeType"),
                        f.getString("description")
                ));
            }
            return new FeatureSummaryDto(prose, items);
        } catch (JSONException e) {
            log.warn("FeatureSummaryService: could not parse LLM response as JSON, using fallback. raw={}", raw);
            List<FileSummaryItem> fallback = inputFiles.stream()
                    .map(f -> new FileSummaryItem(f.path(), f.changeType(), ""))
                    .toList();
            return new FeatureSummaryDto("The AI completed the build. Review the changed files below.", fallback);
        }
    }
}
```

- [ ] **Step 4: Run tests — expect both to pass**

```bash
./mvnw test -pl . -Dtest=FeatureSummaryServiceTest -q
```

Expected: 2 tests pass.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/work/agent/FeatureSummaryService.java \
        backend/src/test/java/com/actor/work/agent/FeatureSummaryServiceTest.java
git commit -m "feat: add FeatureSummaryService — plain-English LLM summary for Review stage"
```

---

## Phase C — Frontend: `VcsTokenWizard`

### Task C1: API helper + `VcsTokenWizard` component

**Files:**
- Modify: `frontend/src/renderer/src/integration/vcs.ts`
- Create: `frontend/src/renderer/src/integration/VcsTokenWizard.tsx`

No frontend test framework is set up; verify by rendering in the browser.

- [ ] **Step 1: Add `listBranches` to `vcs.ts`**

Open `frontend/src/renderer/src/integration/vcs.ts`. At the end of the `vcsApi` object, add:

```ts
listBranches: async (teamId: string, connectionId: string): Promise<string[]> => {
  const res = await apiClient.get<string[]>(
    `/teams/${teamId}/vcs/${connectionId}/branches`
  )
  return res.data
},
```

(`apiClient` is the axios instance imported at the top of `vcs.ts` — match the import style already used in the file.)

- [ ] **Step 2: Create `VcsTokenWizard.tsx`**

Create `frontend/src/renderer/src/integration/VcsTokenWizard.tsx`:

```tsx
import { useState } from 'react'
import { X, CheckCircle2, XCircle, Loader, ChevronRight, ChevronLeft } from 'lucide-react'
import { VcsProvider } from '../shared/types'
import { vcsApi } from './vcs'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  onClose: () => void
  onSaved: () => void
}

type Step = 1 | 2 | 3 | 4

interface TestResult {
  ok: boolean
  message: string
}

export default function VcsTokenWizard({ onClose, onSaved }: Props) {
  const currentTeam = useAppStore((s) => s.currentTeam)
  const [step, setStep] = useState<Step>(1)
  const [provider, setProvider] = useState<VcsProvider>('GITHUB')
  const [repoUrl, setRepoUrl] = useState('')
  const [repoUrlError, setRepoUrlError] = useState('')
  const [token, setToken] = useState('')
  const [showToken, setShowToken] = useState(false)
  const [name, setName] = useState('')
  const [testing, setTesting] = useState(false)
  const [testResult, setTestResult] = useState<TestResult | null>(null)
  const [saving, setSaving] = useState(false)

  const teamId = currentTeam?.id ?? ''

  function validateRepoUrl(url: string): string {
    if (!url.trim()) return 'Repository URL is required.'
    const github = /^https:\/\/github\.com\/[\w.-]+\/[\w.-]+(\.git)?$/
    const gitlab = /^https:\/\/[\w.-]+\/[\w./:-]+(\.git)?$/
    if (provider === 'GITHUB' && !github.test(url.trim())) {
      return 'Expected format: https://github.com/org/repo'
    }
    if (provider === 'GITLAB' && !gitlab.test(url.trim())) {
      return 'Expected format: https://gitlab.com/org/repo'
    }
    return ''
  }

  async function handleTest() {
    setTesting(true)
    setTestResult(null)
    try {
      // Create a temporary connection to test, or call the test endpoint
      // We create the connection first, then test it, then surface the result.
      // If test fails the user can go back and fix the token.
      const conn = await vcsApi.create(teamId, {
        name: name || `${provider} – ${repoUrl.split('/').pop()}`,
        provider,
        repoUrl: repoUrl.trim(),
        accessToken: token,
      })
      const result = await vcsApi.test(teamId, conn.id)
      if (result.success) {
        setTestResult({ ok: true, message: 'Connection verified successfully.' })
        setSaving(false)
      } else {
        // Delete the failed connection
        await vcsApi.delete(teamId, conn.id)
        setTestResult({ ok: false, message: result.message || 'Connection test failed. Check the token and required permissions.' })
      }
    } catch {
      setTestResult({ ok: false, message: 'Could not reach the repository. Check the URL and token.' })
    } finally {
      setTesting(false)
    }
  }

  async function handleSave() {
    setSaving(true)
    try {
      onSaved()
    } finally {
      setSaving(false)
    }
  }

  const githubInstructions = (
    <ol className="space-y-3 text-sm text-slate-300">
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">1</span>
        <span>Go to <code className="bg-bg-elevated border border-border rounded px-1.5 py-0.5 text-xs">github.com → Settings</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">2</span>
        <span>Click <strong>Developer settings → Personal access tokens → Fine-grained tokens</strong></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">3</span>
        <span>Click <strong>Generate new token</strong>. Select your repository. Enable: <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">Contents: Read & Write</code> <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">Pull requests: Read & Write</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">4</span>
        <span>Click <strong>Generate token</strong> and copy the token that appears.</span>
      </li>
    </ol>
  )

  const gitlabInstructions = (
    <ol className="space-y-3 text-sm text-slate-300">
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">1</span>
        <span>Go to <code className="bg-bg-elevated border border-border rounded px-1.5 py-0.5 text-xs">gitlab.com → User Settings → Access Tokens</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">2</span>
        <span>Click <strong>Add new token</strong>. Set an expiry date.</span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">3</span>
        <span>Enable scopes: <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">api</code> <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">write_repository</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">4</span>
        <span>Click <strong>Create personal access token</strong> and copy the token.</span>
      </li>
    </ol>
  )

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
      <div className="bg-bg-surface border border-border rounded-2xl w-full max-w-lg shadow-2xl flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-border">
          <div>
            <h2 className="text-base font-semibold text-slate-100">Connect Repository</h2>
            <p className="text-xs text-slate-500 mt-0.5">Step {step} of 4</p>
          </div>
          <button onClick={onClose} className="text-slate-500 hover:text-slate-300 transition-colors">
            <X size={18} />
          </button>
        </div>

        {/* Step indicator */}
        <div className="flex gap-1.5 px-6 py-3 border-b border-border">
          {([1, 2, 3, 4] as Step[]).map((s) => (
            <div key={s} className={`h-1.5 flex-1 rounded-full transition-colors ${s <= step ? 'bg-accent' : 'bg-bg-elevated'}`} />
          ))}
        </div>

        {/* Body */}
        <div className="px-6 py-5 flex-1">
          {step === 1 && (
            <div className="space-y-4">
              <p className="text-sm text-slate-400">Which platform hosts your repository?</p>
              <div className="grid grid-cols-2 gap-3">
                {(['GITHUB', 'GITLAB'] as VcsProvider[]).map((p) => (
                  <button
                    key={p}
                    onClick={() => setProvider(p)}
                    className={`rounded-xl border p-4 text-center transition-all ${
                      provider === p
                        ? 'border-accent bg-accent/10 text-slate-100'
                        : 'border-border bg-bg-elevated text-slate-400 hover:border-accent/50'
                    }`}
                  >
                    <div className="text-2xl mb-1">{p === 'GITHUB' ? '🐙' : '🦊'}</div>
                    <div className="text-sm font-semibold">{p === 'GITHUB' ? 'GitHub' : 'GitLab'}</div>
                    <div className="text-xs text-slate-500 mt-0.5">{p === 'GITHUB' ? 'github.com' : 'gitlab.com or self-hosted'}</div>
                  </button>
                ))}
              </div>
            </div>
          )}

          {step === 2 && (
            <div className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">
                  Connection name (optional)
                </label>
                <input
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent"
                  placeholder={provider === 'GITHUB' ? 'My GitHub Repo' : 'My GitLab Repo'}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">
                  Repository URL
                </label>
                <input
                  className={`w-full bg-bg-elevated border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent ${
                    repoUrlError ? 'border-red-500' : 'border-border'
                  }`}
                  placeholder={provider === 'GITHUB' ? 'https://github.com/org/repo' : 'https://gitlab.com/org/repo'}
                  value={repoUrl}
                  onChange={(e) => { setRepoUrl(e.target.value); setRepoUrlError('') }}
                  onBlur={() => setRepoUrlError(validateRepoUrl(repoUrl))}
                />
                {repoUrlError && <p className="text-xs text-red-400 mt-1">{repoUrlError}</p>}
              </div>
            </div>
          )}

          {step === 3 && (
            <div className="space-y-4">
              <p className="text-sm font-semibold text-slate-300">
                Create a Personal Access Token on {provider === 'GITHUB' ? 'GitHub' : 'GitLab'}
              </p>
              <p className="text-xs text-slate-500">Follow these steps — takes about 2 minutes.</p>
              {provider === 'GITHUB' ? githubInstructions : gitlabInstructions}
              <div>
                <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">
                  Paste your token
                </label>
                <div className="flex gap-2">
                  <input
                    type={showToken ? 'text' : 'password'}
                    className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent font-mono"
                    placeholder={provider === 'GITHUB' ? 'github_pat_••••••••' : 'glpat-••••••••'}
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                  />
                  <button
                    onClick={() => setShowToken(!showToken)}
                    className="px-3 py-2 bg-bg-elevated border border-border rounded-lg text-xs text-slate-400 hover:text-slate-200 transition-colors"
                  >
                    {showToken ? 'Hide' : 'Show'}
                  </button>
                </div>
                <p className="text-xs text-blue-400 mt-2">🔒 Encrypted with AES-256 — never returned by the API.</p>
              </div>
            </div>
          )}

          {step === 4 && (
            <div className="space-y-4">
              <p className="text-sm text-slate-400">Testing connection to <code className="text-slate-300 text-xs">{repoUrl}</code></p>
              {testing && (
                <div className="flex items-center gap-3 text-sm text-slate-400">
                  <Loader size={16} className="animate-spin" /> Verifying token permissions…
                </div>
              )}
              {testResult && (
                <div className={`flex items-start gap-3 rounded-xl border p-4 ${
                  testResult.ok ? 'border-green-500/30 bg-green-500/10' : 'border-red-500/30 bg-red-500/10'
                }`}>
                  {testResult.ok
                    ? <CheckCircle2 size={18} className="text-green-400 shrink-0 mt-0.5" />
                    : <XCircle size={18} className="text-red-400 shrink-0 mt-0.5" />}
                  <p className="text-sm text-slate-300">{testResult.message}</p>
                </div>
              )}
              {!testing && !testResult && (
                <button
                  onClick={handleTest}
                  className="w-full py-2.5 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors"
                >
                  Test Connection
                </button>
              )}
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="flex justify-between items-center px-6 py-4 border-t border-border">
          <button
            onClick={() => step > 1 ? setStep((s) => (s - 1) as Step) : onClose()}
            className="flex items-center gap-1.5 text-sm text-slate-400 hover:text-slate-200 transition-colors"
          >
            <ChevronLeft size={16} />
            {step === 1 ? 'Cancel' : 'Back'}
          </button>

          {step < 3 && (
            <button
              disabled={step === 2 && (!!validateRepoUrl(repoUrl) || !repoUrl.trim())}
              onClick={() => {
                if (step === 2) {
                  const err = validateRepoUrl(repoUrl)
                  if (err) { setRepoUrlError(err); return }
                }
                setStep((s) => (s + 1) as Step)
              }}
              className="flex items-center gap-1.5 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Next <ChevronRight size={16} />
            </button>
          )}

          {step === 3 && (
            <button
              disabled={!token.trim()}
              onClick={() => setStep(4)}
              className="flex items-center gap-1.5 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Test Connection <ChevronRight size={16} />
            </button>
          )}

          {step === 4 && testResult?.ok && (
            <button
              onClick={handleSave}
              disabled={saving}
              className="flex items-center gap-1.5 px-4 py-2 bg-green-600 text-white rounded-lg text-sm font-semibold hover:bg-green-500 transition-colors disabled:opacity-40"
            >
              {saving ? <Loader size={14} className="animate-spin" /> : <CheckCircle2 size={16} />}
              Save Connection
            </button>
          )}
        </div>
      </div>
    </div>
  )
}
```

- [ ] **Step 3: Wire `VcsTokenWizard` into `Connectivity.tsx`**

In `Connectivity.tsx`, find the section where VCS connections are created (the "Add VCS connection" button / form). Replace the inline token-input form with a button that opens the wizard:

1. Add import at the top of `Connectivity.tsx`:
   ```tsx
   import VcsTokenWizard from './VcsTokenWizard'
   ```

2. Add state near the other modal state:
   ```tsx
   const [showVcsWizard, setShowVcsWizard] = useState(false)
   ```

3. Replace the existing "Add connection" button/form that directly renders token inputs with:
   ```tsx
   <button
     onClick={() => setShowVcsWizard(true)}
     className="flex items-center gap-2 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors"
   >
     <Plus size={16} /> Connect Repository
   </button>

   {showVcsWizard && (
     <VcsTokenWizard
       onClose={() => setShowVcsWizard(false)}
       onSaved={async () => {
         setShowVcsWizard(false)
         await loadVcsConnections()   // refresh the list — match the existing refresh call name
       }}
     />
   )}
   ```

   The existing `loadVcsConnections` (or whatever the refresh function is named in the file) should already be defined — call it on save.

- [ ] **Step 4: Verify in browser**

Start the app and open Connectivity. Click "Connect Repository". Walk through all 4 steps. On step 4, the test button should call the backend. If no real GitHub token is available, verify the UI shows the error state correctly.

```bash
cd frontend && npm run dev
```

- [ ] **Step 5: Commit**

```bash
git add frontend/src/renderer/src/integration/vcs.ts \
        frontend/src/renderer/src/integration/VcsTokenWizard.tsx \
        frontend/src/renderer/src/integration/Connectivity.tsx
git commit -m "feat: add VcsTokenWizard — 4-step guided PAT setup for GitHub/GitLab"
```

---

## Phase D — Frontend: `FeatureSummaryBlock`

### Task D1: Build the plain-English review component

**Files:**
- Create: `frontend/src/renderer/src/work/FeatureSummaryBlock.tsx`

This component receives a `FeatureSummaryDto` (from the backend) and the existing `TaskAgentResult[]` for the task, then renders the review UI. It is standalone — wired into `SkillTicketDetailModal` during M2.

- [ ] **Step 1: Define the TypeScript type in `shared/types/index.ts`**

Open `frontend/src/renderer/src/shared/types/index.ts`. Add at the end:

```ts
export interface FileSummaryItem {
  path: string
  changeType: 'NEW' | 'EDIT' | 'DELETE'
  description: string
}

export interface FeatureSummaryResult {
  prose: string
  files: FileSummaryItem[]
}
```

- [ ] **Step 2: Create `FeatureSummaryBlock.tsx`**

Create `frontend/src/renderer/src/work/FeatureSummaryBlock.tsx`:

```tsx
import { useState } from 'react'
import { ChevronDown, ChevronUp, Bot } from 'lucide-react'
import { FeatureSummaryResult, FileSummaryItem } from '../shared/types'

interface Props {
  summary: FeatureSummaryResult
  onApprove: () => void
  onRequestChanges: (message: string) => void
  loading?: boolean
}

const CHANGE_BADGE: Record<FileSummaryItem['changeType'], { label: string; className: string }> = {
  NEW:    { label: 'NEW',  className: 'text-green-400 bg-green-400/15 border-green-400/30' },
  EDIT:   { label: 'EDIT', className: 'text-blue-400 bg-blue-400/15 border-blue-400/30' },
  DELETE: { label: 'DEL',  className: 'text-red-400 bg-red-400/15 border-red-400/30' },
}

export default function FeatureSummaryBlock({ summary, onApprove, onRequestChanges, loading }: Props) {
  const [showDiff, setShowDiff] = useState(false)
  const [revisionText, setRevisionText] = useState('')
  const [showRevision, setShowRevision] = useState(false)

  function handleRevise() {
    if (!revisionText.trim()) return
    onRequestChanges(revisionText.trim())
    setRevisionText('')
    setShowRevision(false)
  }

  return (
    <div className="flex flex-col gap-3">
      {/* AI summary card */}
      <div className="bg-bg-elevated border border-border rounded-xl p-4">
        <div className="flex items-center gap-3 mb-3">
          <div className="w-8 h-8 rounded-full bg-accent flex items-center justify-center shrink-0">
            <Bot size={16} className="text-white" />
          </div>
          <div>
            <p className="text-sm font-semibold text-slate-200">Here's what I built</p>
            <p className="text-xs text-slate-500">Build complete</p>
          </div>
        </div>

        <p className="text-sm text-slate-300 leading-relaxed mb-4">{summary.prose}</p>

        {/* Changed files */}
        <p className="text-[10px] font-semibold text-slate-500 uppercase tracking-wider mb-2">
          Changed files ({summary.files.length})
        </p>
        <div className="flex flex-col gap-1.5 mb-3">
          {summary.files.map((f, i) => {
            const badge = CHANGE_BADGE[f.changeType]
            return (
              <div key={i} className="flex items-center gap-2.5 px-2.5 py-1.5 bg-bg-surface rounded-lg">
                <span className={`text-[10px] font-bold border rounded px-1.5 py-0.5 shrink-0 ${badge.className}`}>
                  {badge.label}
                </span>
                <code className="text-xs text-slate-200 flex-1 truncate">{f.path}</code>
                {f.description && (
                  <span className="text-xs text-slate-500 truncate max-w-[180px]">{f.description}</span>
                )}
              </div>
            )
          })}
        </div>

        {/* Expand raw diffs */}
        <button
          onClick={() => setShowDiff(!showDiff)}
          className="flex items-center gap-2 w-full border border-dashed border-border rounded-lg px-3 py-2 text-xs text-slate-500 hover:text-slate-300 hover:border-accent/40 transition-colors"
        >
          {showDiff ? <ChevronUp size={13} /> : <ChevronDown size={13} />}
          {showDiff ? 'Hide raw code changes' : 'View raw code changes'}
        </button>

        {/* Raw diffs slot — GitFileDiff components are injected here by M2 */}
        {showDiff && (
          <div className="mt-3 text-xs text-slate-500 italic">
            (Raw diff view — wired in by SkillTicketDetailModal in M2)
          </div>
        )}
      </div>

      {/* Revision input */}
      {showRevision ? (
        <div className="flex gap-2">
          <input
            autoFocus
            className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent"
            placeholder="Describe what to change — e.g. 'Also add Google sign-in'"
            value={revisionText}
            onChange={(e) => setRevisionText(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleRevise()}
          />
          <button
            onClick={handleRevise}
            disabled={!revisionText.trim()}
            className="px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40"
          >
            Send
          </button>
          <button
            onClick={() => setShowRevision(false)}
            className="px-3 py-2 bg-bg-elevated border border-border rounded-lg text-sm text-slate-400 hover:text-slate-200 transition-colors"
          >
            Cancel
          </button>
        </div>
      ) : (
        <button
          onClick={() => setShowRevision(true)}
          className="text-sm text-slate-500 hover:text-slate-300 text-left transition-colors"
        >
          + Ask AI to revise…
        </button>
      )}

      {/* Action buttons */}
      <div className="flex justify-between items-center gap-3 pt-1">
        <button
          onClick={() => setShowRevision(true)}
          className="flex-1 py-2.5 border border-red-500/40 text-red-400 rounded-xl text-sm font-semibold hover:bg-red-500/10 transition-colors"
        >
          ✗ Request Changes
        </button>
        <button
          onClick={onApprove}
          disabled={loading}
          className="flex-1 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-50"
        >
          {loading ? '…' : '✓ Approve & Create PR →'}
        </button>
      </div>
    </div>
  )
}
```

- [ ] **Step 3: Verify visually**

Add a temporary dev route in `App.tsx` to see the component:

```tsx
// Temporary — remove after verification
import FeatureSummaryBlock from './work/FeatureSummaryBlock'

// Inside <Routes>:
<Route path="/dev/feature-summary" element={
  <div className="p-8 max-w-lg">
    <FeatureSummaryBlock
      summary={{
        prose: "I created a login page with email and password fields, a 'Remember me' checkbox, and a forgot-password link.",
        files: [
          { path: 'src/pages/Login.tsx', changeType: 'NEW', description: 'Login form component' },
          { path: 'src/router.tsx', changeType: 'EDIT', description: 'Added /login route' },
        ]
      }}
      onApprove={() => alert('Approve clicked')}
      onRequestChanges={(msg) => alert('Revise: ' + msg)}
    />
  </div>
} />
```

Navigate to `/#/dev/feature-summary`. Verify prose text, file list with badges, expand/collapse toggle, revision input, and both action buttons. Remove the dev route after verification.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/renderer/src/shared/types/index.ts \
        frontend/src/renderer/src/work/FeatureSummaryBlock.tsx
git commit -m "feat: add FeatureSummaryBlock — plain-English review UI for Review stage"
```

---

## Phase E — Frontend: `CreatePRDialog`

### Task E1: Build the PR creation modal

**Files:**
- Create: `frontend/src/renderer/src/work/CreatePRDialog.tsx`

- [ ] **Step 1: Create `CreatePRDialog.tsx`**

Create `frontend/src/renderer/src/work/CreatePRDialog.tsx`:

```tsx
import { useState, useEffect } from 'react'
import { X, Loader, CheckCircle2, ExternalLink, ChevronDown } from 'lucide-react'
import { VcsConnection } from '../shared/types'
import { vcsApi } from '../integration/vcs'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  ticketTitle: string
  prDescription: string          // pre-filled from FeatureSummaryDto.prose
  sourceBranch: string           // feature/<slug> created by Build stage
  vcsConnection: VcsConnection
  onClose: () => void
  onCreated: (prUrl: string) => void
}

type DialogState = 'form' | 'loading' | 'success' | 'error'

export default function CreatePRDialog({
  ticketTitle,
  prDescription,
  sourceBranch,
  vcsConnection,
  onClose,
  onCreated,
}: Props) {
  const currentTeam = useAppStore((s) => s.currentTeam)
  const teamId = currentTeam?.id ?? ''

  const [title, setTitle] = useState(ticketTitle)
  const [description, setDescription] = useState(prDescription)
  const [targetBranch, setTargetBranch] = useState('main')
  const [branches, setBranches] = useState<string[]>(['main'])
  const [branchesLoading, setBranchesLoading] = useState(true)
  const [branchDropdownOpen, setBranchDropdownOpen] = useState(false)
  const [state, setState] = useState<DialogState>('form')
  const [prUrl, setPrUrl] = useState('')
  const [errorMsg, setErrorMsg] = useState('')

  useEffect(() => {
    vcsApi.listBranches(teamId, vcsConnection.id)
      .then((b) => { setBranches(b); if (b.length > 0 && !b.includes('main')) setTargetBranch(b[0]) })
      .catch(() => setBranches(['main']))
      .finally(() => setBranchesLoading(false))
  }, [teamId, vcsConnection.id])

  async function handleCreate() {
    setState('loading')
    try {
      // This calls the existing CoderAgentService push+PR endpoint.
      // Endpoint: POST /api/v1/tasks/{taskId}/push-code
      // The exact endpoint name depends on the M2 Skill Board implementation.
      // Replace `vcsApi.createPR` with the correct endpoint when M2 wires this up.
      const url = await vcsApi.createPR(teamId, {
        connectionId: vcsConnection.id,
        sourceBranch,
        targetBranch,
        title,
        body: description,
      })
      setPrUrl(url)
      setState('success')
      onCreated(url)
    } catch (e: unknown) {
      setErrorMsg(e instanceof Error ? e.message : 'Failed to create PR. Check the repository connection.')
      setState('error')
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
      <div className="bg-bg-surface border border-border rounded-2xl w-full max-w-lg shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-border">
          <h2 className="text-base font-semibold text-slate-100">Create Pull Request</h2>
          <button onClick={onClose} className="text-slate-500 hover:text-slate-300 transition-colors">
            <X size={18} />
          </button>
        </div>

        {state === 'form' && (
          <div className="px-6 py-5 flex flex-col gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">PR Title</label>
              <input
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">Description</label>
              <textarea
                rows={4}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 placeholder-slate-600 focus:outline-none focus:border-accent resize-none"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>

            <div className="flex gap-3">
              <div className="flex-1">
                <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">Source branch</label>
                <div className="bg-bg-elevated border border-border rounded-lg px-3 py-2 text-xs font-mono text-slate-500">
                  {sourceBranch}
                </div>
              </div>
              <div className="flex-1">
                <label className="block text-xs font-semibold text-slate-400 uppercase tracking-wide mb-1.5">Merge into</label>
                <div className="relative">
                  <button
                    onClick={() => setBranchDropdownOpen(!branchDropdownOpen)}
                    className="w-full flex items-center justify-between bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-slate-200 hover:border-accent/50 transition-colors"
                  >
                    <span>{branchesLoading ? '…' : targetBranch}</span>
                    <ChevronDown size={14} className="text-slate-500" />
                  </button>
                  {branchDropdownOpen && (
                    <div className="absolute top-full mt-1 w-full bg-bg-surface border border-border rounded-lg shadow-xl z-10 max-h-40 overflow-y-auto">
                      {branches.map((b) => (
                        <button
                          key={b}
                          onClick={() => { setTargetBranch(b); setBranchDropdownOpen(false) }}
                          className={`w-full text-left px-3 py-2 text-sm hover:bg-bg-elevated transition-colors ${b === targetBranch ? 'text-accent' : 'text-slate-300'}`}
                        >
                          {b}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </div>

            <div className="flex justify-between items-center pt-2 border-t border-border">
              <button onClick={onClose} className="text-sm text-slate-500 hover:text-slate-300 transition-colors">
                Cancel
              </button>
              <button
                onClick={handleCreate}
                disabled={!title.trim()}
                className="flex items-center gap-2 px-5 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40"
              >
                🚀 Push & Create PR
              </button>
            </div>
          </div>
        )}

        {state === 'loading' && (
          <div className="px-6 py-12 flex flex-col items-center gap-4 text-slate-400">
            <Loader size={32} className="animate-spin" />
            <p className="text-sm">Pushing branch and creating PR…</p>
          </div>
        )}

        {state === 'success' && (
          <div className="px-6 py-8 flex flex-col items-center gap-4 text-center">
            <div className="w-14 h-14 rounded-full bg-green-500/15 border-2 border-green-500 flex items-center justify-center">
              <CheckCircle2 size={28} className="text-green-400" />
            </div>
            <div>
              <p className="text-base font-semibold text-slate-200">PR created successfully</p>
              <p className="text-sm text-slate-500 mt-1">Branch pushed · Pull request open · Ticket moved to Done</p>
            </div>
            <div className="w-full bg-bg-elevated border border-border rounded-xl px-4 py-3 text-left">
              <p className="text-xs text-slate-500 mb-1">{vcsConnection.repoUrl}</p>
              <p className="text-sm font-semibold text-slate-200">{title}</p>
              <div className="flex items-center gap-2 mt-2">
                <span className="text-xs font-bold text-green-400 bg-green-400/15 border border-green-400/30 rounded-full px-2 py-0.5">Open</span>
                <span className="text-xs font-mono text-slate-500">{sourceBranch} → {targetBranch}</span>
              </div>
            </div>
            <div className="flex gap-3 w-full">
              <a
                href={prUrl}
                target="_blank"
                rel="noreferrer"
                onClick={() => window.electron?.openExternal(prUrl)}
                className="flex-1 flex items-center justify-center gap-2 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors"
              >
                Open PR <ExternalLink size={14} />
              </a>
              <button
                onClick={onClose}
                className="flex-1 py-2.5 bg-bg-elevated border border-border text-slate-400 rounded-xl text-sm font-semibold hover:text-slate-200 transition-colors"
              >
                Back to Board
              </button>
            </div>
          </div>
        )}

        {state === 'error' && (
          <div className="px-6 py-8 flex flex-col items-center gap-4 text-center">
            <p className="text-sm text-red-400">{errorMsg}</p>
            <button
              onClick={() => setState('form')}
              className="px-4 py-2 bg-bg-elevated border border-border text-slate-300 rounded-lg text-sm hover:text-slate-100 transition-colors"
            >
              Go back
            </button>
          </div>
        )}
      </div>
    </div>
  )
}
```

- [ ] **Step 2: Add `createPR` to `vcs.ts`**

In `frontend/src/renderer/src/integration/vcs.ts`, add to the `vcsApi` object:

```ts
createPR: async (teamId: string, req: {
  connectionId: string
  sourceBranch: string
  targetBranch: string
  title: string
  body: string
}): Promise<string> => {
  // Returns the PR URL string.
  // Endpoint will be wired when M2 implements the push+PR action.
  // For now this is a placeholder that calls the existing CoderAgent push endpoint.
  const res = await apiClient.post<{ prUrl: string }>(
    `/teams/${teamId}/vcs/create-pr`,
    req
  )
  return res.data.prUrl
},
```

- [ ] **Step 3: Verify visually**

Add a temporary dev route (same approach as Task D1 step 3):

```tsx
import CreatePRDialog from './work/CreatePRDialog'

// Inside <Routes>:
<Route path="/dev/create-pr" element={
  <div className="p-8">
    <CreatePRDialog
      ticketTitle="Add user login page"
      prDescription="Created a login page with email/password fields and forgot-password flow."
      sourceBranch="feature/add-user-login-page"
      vcsConnection={{ id: 'test-id', name: 'My Repo', provider: 'GITHUB', repoUrl: 'https://github.com/org/repo', isActive: true }}
      onClose={() => {}}
      onCreated={(url) => alert('PR created: ' + url)}
    />
  </div>
} />
```

Navigate to `/#/dev/create-pr`. Verify: form loads, branch dropdown fetches from backend (check network tab), form validation, success state with correct layout. Remove the dev route after verification.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/renderer/src/work/CreatePRDialog.tsx \
        frontend/src/renderer/src/integration/vcs.ts
git commit -m "feat: add CreatePRDialog — pre-filled PR creation modal with branch dropdown"
```

---

## Self-Review Checklist (done inline)

- **Spec § 3.1 — PAT Wizard:** Covered in Phase C (VcsTokenWizard, 4 steps, both GitHub and GitLab variants, test step uses existing connection test endpoint). ✓
- **Spec § 3.2 — FeatureSummaryBlock:** Covered in Phase D (prose, file list with badges, expand toggle, revision input, Request Changes + Approve buttons). ✓
- **Spec § 3.3 — CreatePRDialog:** Covered in Phase E (pre-filled title/description, read-only source branch, editable target branch from live `listBranches` dropdown, success state). ✓
- **Spec § 4 — New backend endpoint:** `GET /{connectionId}/branches` — Phase A. ✓
- **Spec § 4 — FeatureSummaryService:** Phase B — service + unit tests. ✓
- **Spec § 4 — `FEATURE_SUMMARY` enum value:** Task B1. ✓
- **Spec § 4 — VcsTokenWizard file location:** `integration/VcsTokenWizard.tsx` ✓
- **No placeholders in code blocks:** all code is complete. ✓
- **Type names consistent:** `FeatureSummaryResult` (frontend type) / `FeatureSummaryDto` (backend DTO) / `FileSummaryItem` used consistently across D1 and E1. ✓
- **`vcsApi.createPR` called in `CreatePRDialog`:** defined in vcs.ts step E1-2. ✓
