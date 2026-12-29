---
trigger:
  path: "**/*"
---

# ACTOR Platform Coding Standards & Development Guidelines

This rule applies to all agents modifying the ACTOR codebase. All code edits, new services, components, and pipelines must conform to these conventions.

---

## 1. Security & Configuration
* **Zero Plaintext Secrets**: NEVER hardcode API keys, signing secrets, JWT keys, or database passwords into code.
* **Environment Placeholders**: All sensitive credentials must resolve via environment variables (e.g., `JWT_SECRET`, `ENCRYPTION_KEY`, `ANTHROPIC_API_KEY`).
* **Desktop Sandboxing**: In Electron, keep `contextIsolation: true`, `nodeIntegration: false`, and `sandbox: true`. Never disable security boundaries.
* **Input Validation**:
  * Backend endpoints must validate request payloads using Jakarta Bean Validation (`@Valid`, `@NotBlank`, etc.).
  * Frontend forms and inputs must validate data before dispatching API requests.

---

## 2. Spring Boot Backend Guidelines
* **Domain-Driven Design (DDD)**: Keep code organized in proper domain packages (`identity`, `team`, `work`, `collaboration`, `integration`, `shared`).
* **Layer Separation**:
  * **Controller**: Handles HTTP request parsing, response codes, and security checks (`@PreAuthorize`).
  * **Service**: Encapsulates business logic, transactions (`@Transactional`), and event publishing.
  * **Repository**: Spring Data JPA interfaces; avoid raw native SQL unless specifically needed.
* **Entity / DTO Separation**: Never expose JPA Entities directly in REST controllers or IPC payloads. Always map to/from dedicated DTO records.
* **Database Evolution**: Use Flyway migrations under `src/main/resources/db/migration/`. Never rely on auto-generated schemas in production.
* **Structured Logging**: Use SLF4J (`@Slf4j`) with parameter tokens `log.info("...", arg)`. Do not use `System.out.println`.

---

## 3. Electron & React Frontend Guidelines
* **State Management**: All API communication and shared state transitions must happen via `useAppStore` actions. Never call Axios directly from React components.
* **Token Storage**: Persist auth tokens in `electron-store` through IPC calls (`window.electron.getAuthToken`). Never store authentication tokens in browser `localStorage`.
* **Optimistic UI**: Use helper functions `findTask()` and `patchTask()` for immediate visual feedback on drag-and-drop actions.
* **Tailwind CSS 4**: Theme tokens are declared in `@theme` blocks in the global CSS stylesheet. Do not add a `tailwind.config.js`.

---

## 4. Testing & Verification
* **Frontend**: Verify code with `npm run build` and `npm test` inside `frontend/`.
* **Backend**: Verify compilation and unit/integration tests with `mvn compile -DskipTests` and `mvn test` inside `backend/`.
