---
trigger:
  path: "backend/**"
---

# Backend Development Rules (Spring Boot 4 + Java 25)

These rules apply whenever viewing or editing files in the `backend/` directory.

---

## 1. Architecture & Domain-Driven Design (DDD)
- Backend code resides under `backend/src/main/java/com/actor/`.
- Organize classes strictly by domain package: `identity`, `team`, `work`, `collaboration`, `integration`, `llm`, `shared`.
- Keep dependencies unidirectional and clear between packages.

---

## 2. API & Data Handling
- **DTOs Only**: Never return JPA Entities directly from `@RestController` methods. Always map between entities and DTOs using `DtoMapper` or dedicated mapper methods.
- **Transactions**: Apply `@Transactional` to mutation methods in the service layer. Mark read-only queries with `@Transactional(readOnly = true)`.
- **Security Expressions**: Secure team endpoints using `@PreAuthorize("@teamSecurity.isMember(#teamId)")`.
- **Validation**: Enforce Jakarta Bean Validation (`@Valid`, `@NotNull`, `@NotBlank`, `@Size`) on all request bodies.

---

## 3. Database Evolution & Flyway
- Schema changes must be added as new versioned migration files in `backend/src/main/resources/db/migration/` (e.g. `V9__name.sql`).
- Hibernate is configured with `ddl-auto: validate` — it will never generate or alter tables automatically.

---

## 4. Verification Commands
- `mvn compile -DskipTests`: Quickly check Java syntax and type correctness.
- `mvn test`: Execute unit and integration tests (uses PostgreSQL + pgvector Testcontainers).
- `mvn spring-boot:run`: Launch the local development backend server.
