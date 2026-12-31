# AGENTS.md — ACTOR Agent Conventions

This file provides workspace rules and entry points for AI agents interacting with the ACTOR codebase.

For full architectural blueprints, detailed documentation, and commands, consult [GEMINI.md](GEMINI.md).

---

## Quick Navigation

- **Project Core Instructions**: [GEMINI.md](GEMINI.md)
- **Engineering and Documentation Guide**: [docs/engineering-guide.md](docs/engineering-guide.md)
- **Frontend Guidelines**: [frontend/GEMINI.md](frontend/GEMINI.md)
- **Backend Guidelines**: [backend/GEMINI.md](backend/GEMINI.md)
- **Workspace Customization**: [.agents/](.agents)
  - Rules: [.agents/rules/](.agents/rules)
  - Skills: [.agents/skills/](.agents/skills)
  - Agents: [.agents/agents/](.agents/agents)
  - In-Depth Docs: [.agents/docs/](.agents/docs)

---

## Key Invariants for All Agents

1. **Safety First**:
   - Never expose credentials or hardcode secrets into source files.
   - Respect Electron context isolation (`contextIsolation: true`, `sandbox: true`).
   - Use parameterized process execution (`spawn`), never raw string shell interpretation (`exec`).

2. **Domain-Driven Design (DDD)**:
   - Backend changes must strictly respect domain boundaries (`identity`, `team`, `work`, `collaboration`, `integration`).
   - Frontend changes must follow domain component folders (`identity/`, `team/`, `work/`, `collaboration/`, `integration/`, `shared/`).

3. **Verification**:
   - Always run the relevant build and test suite after making modifications:
     - Frontend: `npm run build` or `npm test` inside `frontend/`
     - Backend: `mvn compile -DskipTests` or `mvn test` inside `backend/`

4. **Rulewright Contracts**:
   - Only change `*Contract.java`, files in `backend/src/test/contracts`, and acceptance tests (`@ContractTest`, `@ContractApproval`, `@TestValueSource`) when the task explicitly asks for it.
   - Never set `rulewright.approve`, use `checkStrength = false`, add to `allowed`, narrow test values, or lower `tries` to turn a test green.
   - When a contract test fails, follow the counterexample and fix the implementation. Report acceptance reports in `backend/target/contracts`.
