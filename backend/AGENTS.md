# Backend — AGENTS.md

Backend Agent conventions for Spring Boot 4 + Java 25.
See [backend/GEMINI.md](GEMINI.md) for complete architecture details.

Key points:
- Always use DTOs on API boundaries (never expose JPA Entities directly).
- Apply `@Transactional` to mutation service methods.
- Enforce `@PreAuthorize("@teamSecurity.isMember(#teamId)")` on team-scoped controllers.
- Use Flyway migrations for schema evolution (`ddl-auto: validate`).
- SLF4J structured logging only (`@Slf4j`).
- Only change Rulewright `*Contract.java`, `src/test/contracts`, and `*ContractTest.java` when explicitly requested; never set `rulewright.approve`, `checkStrength = false`, `allowed`, narrow test values, or lower `tries`.
- Run `mvn compile -DskipTests` and `mvn test` to verify changes.
