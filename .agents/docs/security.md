# Security

## Threat Model

ACTOR handles sensitive data: JWT tokens, VCS access tokens, MCP personal tokens, and LLM-generated content. The Electron renderer is the primary attack surface — it renders user-controlled content and communicates with external services.

---

## Authentication & Authorization

### JWT Authentication

- **Algorithm:** HMAC-SHA256
- **Secret:** `JWT_SECRET` env var (min 256 bits, enforced at startup)
- **Token lifetime:** 8 hours
- **JWT claims:** `userId`, `email`, `role`, `teamIds`, `exp`
- **Filter:** `JwtAuthenticationFilter` validates every request (except `/auth/**`)
- **Logout:** Token added to blocklist (DB or Redis), client clears token

### Token Storage (Frontend)

| Storage          | Risk        | Used? | Why                                     |
|------------------|-------------|-------|-----------------------------------------|
| localStorage     | XSS readable | NO   | Accessible to any script in renderer     |
| electron-store   | Encrypted   | YES  | Main-process only, renderer via IPC      |
| cookie (HttpOnly)| CSRF risk   | NO   | Electron doesn't need cookies for JWT    |

**Implementation:**
- `window.electron.setAuthToken(token)` → IPC → `store.set('authToken', token)` in main process
- `window.electron.getAuthToken()` → IPC → `store.get('authToken')` in main process
- Axios interceptor calls `getAuthToken()` via IPC on every request
- 401 response → `setAuthToken(null)` + reload

### Authorization Matrix

| Action                        | Required Role              |
|-------------------------------|----------------------------|
| Read/write own data           | Authenticated              |
| Read team data                | Team member                |
| Write team data               | Team member                |
| Assign/unassign tasks         | Team member                |
| Edit agent prompts            | ADMIN                      |
| Manage VCS connections        | TEAM_ADMIN or ADMIN        |
| Manage MCP connections        | Team member                |
| Manage users                  | ADMIN                      |

**Implementation:** `@PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")` on team-scoped endpoints. Team membership checked from `teamIds` in JWT — no DB lookup per request.

---

## Electron Security

### Hardening Configuration

```typescript
webPreferences: {
  contextIsolation: true,   // Separate JS contexts
  nodeIntegration: false,   // No Node.js in renderer
  sandbox: true             // OS-level process isolation
}
```

### IPC API Whitelist (preload/index.ts)

Only these functions are exposed to renderer via `contextBridge`:
- `checkDependencies`, `getUser`, `setUser`, `clearUser`
- `getBackendUrl`, `setBackendUrl`
- `getAuthToken`, `setAuthToken`
- `minimize`, `maximize`, `close`
- `runAgent` (dev fallback only)

No raw `ipcRenderer` access. No `fs`, `child_process`, or `net` modules exposed.

The checks behind the file and link functions live in `frontend/src/main/guards.ts`:
- `readFile`, `writeFile`: only inside a project folder, after resolving symlinks. The app data folder (auth token) and `.git` (hooks run code) are always refused.
- `setLocalProjectPath`: only accepts a folder the user picked in the folder dialog of the running app.
- `openExternal`, `window.open`: only `http:`, `https:` and `mailto:`. The app window itself never navigates to another page.

### Command Execution

**CRITICAL:** Never use `exec()` with string interpolation — shell injection risk.

```typescript
// WRONG — shell injection via ticketContext
exec(`claude --print "${prompt.replace(/"/g, '\\"')}"`)

// CORRECT — spawn with array args, no shell parsing
spawn('claude', ['--print', prompt], { timeout: 120000 })
```

---

## Backend Security

### Password Security

- BCrypt with strength 12 (cost factor 2^12 = 4096 iterations)
- Never log or return passwords in any form
- Password minimum: 8 characters (enforced by Jakarta Validation)

### Token Encryption (VCS + MCP)

All access tokens and personal tokens stored AES-256 encrypted in database:

```
Encryption key: ENCRYPTION_KEY env var (32 bytes = 256 bits)
Algorithm: AES/GCM/NoPadding (authenticated encryption)
Storage: encrypted hex string in database column
Decryption: only at runtime in service layer, never logged
```

**Tokens are NEVER returned in API responses.** DTOs omit `accessToken` and `personalToken` fields entirely.

### Rate Limiting

| Endpoint                     | Limit                     | Implementation          |
|------------------------------|---------------------------|-------------------------|
| `POST /auth/login`           | 5 req/min per IP          | Bucket4J / Redis        |
| `POST /auth/register`        | 3 req/min per IP          | Bucket4J / Redis        |
| `POST /tasks/{id}/agent-message` | 10 req/min per user  | Bucket4J / Redis        |
| `POST /tasks/{id}/coder-action`  | 5 req/min per user   | Bucket4J / Redis        |

### Input Validation

- **Jakarta Bean Validation** on all request DTOs: `@Valid`, `@NotBlank`, `@Size`, `@Email`, `@Pattern`
- **UUID path parameters:** validated on format before DB lookup
- **No trust of frontend data** — server-side validation is mandatory
- **SQL injection prevention:** JPA parameterized queries, no string concatenation in native queries
- **pgvector queries:** use named parameters (`:queryVector`, `:teamId`)

### Push Target

Every push goes through `PushBranch.require` (`integration/vcs`). It refuses `main`, `master`, the default branch of the connection and the one the provider reports, and names that could change the API URL (`..`, `?`, `#`, `%`, `refs/…`). If the provider cannot name its default branch, nothing is pushed.

### CORS

```
Allowed origins: app:// (Electron production), http://localhost:* (dev)
Allowed methods: GET, POST, PUT, PATCH, DELETE
Allowed paths:   /api/v1/**
```

No wildcard origins. No credentials header exposure.

### Error Responses

Standard format — never leak stack traces or internal details:
```json
{ "status": 404, "error": "NOT_FOUND", "message": "Task not found", "timestamp": "..." }
```

`GlobalExceptionHandler` (`@ControllerAdvice`) catches all exceptions and formats consistently.

---

## Secrets Management

### Required Environment Variables

| Variable          | Purpose                        | Generation                         |
|-------------------|--------------------------------|------------------------------------|
| `JWT_SECRET`      | JWT signing key (256+ bit)     | `openssl rand -base64 32`         |
| `ENCRYPTION_KEY`  | AES-256 key for VCS/MCP tokens | `openssl rand -hex 32`            |
| `ANTHROPIC_API_KEY` | Claude API access            | Anthropic Console                  |
| `DB_PASSWORD`     | PostgreSQL password            | `openssl rand -base64 24`         |

### Rules

- `.env` is in `.gitignore` — **never commit**
- `.env.example` documents required vars with placeholder values
- Docker Compose uses `${VAR:?VAR is required}` for critical secrets
- No hardcoded credentials anywhere in source code

---

## Security Checklist (for code review)

- [ ] `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`
- [ ] JWT in electron-store, not localStorage
- [ ] `spawn()` not `exec()` for all CLI calls
- [ ] No `dangerouslySetInnerHTML` in React components
- [ ] No secrets in source code or committed files
- [ ] All API endpoints have `@PreAuthorize` or public annotation
- [ ] DTOs omit `accessToken`, `personalToken`, `passwordHash`, `systemPrompt`
- [ ] All request DTOs have `@Valid` + Jakarta constraints
- [ ] Native SQL queries use parameterized inputs only
- [ ] CORS does not allow wildcard origins
