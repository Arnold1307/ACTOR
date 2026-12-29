# Backend — GEMINI.md

Spring Boot 4 (Java 25) Backend for ACTOR.

Detailed architecture: [.agents/docs/design.md](../.agents/docs/design.md) and [.agents/docs/api.md](../.agents/docs/api.md)

---

## Tech Stack

- **Runtime & Language**: Java 25 LTS
- **Framework**: Spring Boot 4.2.0
- **Security**: Spring Security + JWT (HMAC-SHA256) + AES-256 field encryption
- **Database Access**: Spring Data JPA / Hibernate 7, Flyway 13 migrations
- **Database Engine**: PostgreSQL 16 with `pgvector` extension
- **AI & Agent Services**: Anthropic Java SDK, Spring AI 2.1.0, OkHttp 5.5.1
- **API Documentation / JSON compatibility**: springdoc-openapi 3.2.0, Jackson 2.22.4 (legacy integrations)
- **Integration Testing**: Testcontainers 2.0.5
- **Build System**: Maven (via `mvn.cmd` / global `mvn`)

---

## Directory Structure (Domain-Driven Design)

```text
backend/src/main/java/com/actor/
├── identity/
│   ├── user/          User, UserRole, UserRepository, UserService, UserController, UserDto, UpdateUserRequest
│   └── auth/          AuthService, AuthController, AuthResponse, LoginRequest, RegisterRequest
├── team/              Team, TeamRepository, TeamService, TeamController, TeamDto, TeamMemberDto, CreateTeamRequest, AddMemberRequest
├── work/
│   ├── sprint/        Sprint, SprintStatus, SprintRepository, SprintService, SprintController, SprintDto, *Request
│   ├── backlog/       Backlog, BacklogRepository, BacklogService, BacklogController, CreateBacklogTaskRequest
│   ├── task/          Task, TaskComment, TaskColumn, TaskPriority, CommentAuthorType, TaskRepository, TaskService, TaskController, TaskDto, *Request
│   └── agent/         Agent, AgentRole, AgentRepository, AgentService, AgentMessageService, CoderAgentService, AgentController, AgentDto, *Request
├── collaboration/
│   ├── message/       Message, MessageRead, MessageRepository, MessageReadRepository, MessageService, MessageController, MessageDto, *Request
│   └── document/      Document, DocumentSourceType, DocumentRepository, DocumentService, DocumentController, DocumentDto, *Request
├── integration/
│   ├── vcs/           VcsConnection, VcsProvider, VcsConnectionRepository, VcsConnectionService, VcsConnectionController, VcsClient, GitHubClient, GitLabClient, VcsClientFactory, FileContent, *Dto
│   ├── mcp/           McpConnection, McpProvider, McpConnectionRepository, McpConnectionService, McpConnectionController, *Dto
│   └── rag/           EmbeddingDocument, EmbeddingSourceType, EmbeddingDocumentRepository, EmbeddingService, RagContextBuilder, RagIndexingService, RagService, RagController, *Dto
├── llm/               LlmClient, AnthropicLlmClient, OpenAiLlmClient, PromptBuilder
└── shared/
    ├── config/        AnthropicConfig, EncryptionConfig, JwtConfig, SecurityConfig, UploadConfig
    ├── security/      JwtAuthenticationFilter, JwtService, TeamSecurity
    ├── exception/     GlobalExceptionHandler, ResourceNotFoundException, UnauthorizedException, VcsIntegrationException
    ├── service/       EncryptionService, FileStorageService, FileController
    └── mapper/        DtoMapper
```

---

## Key Rules & Invariants

1. **DTO Decoupling**: Always serialize and deserialize DTO records/classes. Never expose JPA Entities directly through `@RestController` endpoints.
2. **Transaction Boundaries**: Annotate service methods performing state mutations with `@Transactional`. Keep read-only queries with `@Transactional(readOnly = true)`.
3. **Security Annotations**: Restrict team-scoped endpoints with `@PreAuthorize("@teamSecurity.isMember(#teamId)")` or role checks.
4. **Input Validation**: Use Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Size`, `@Min`, `@Max`) on all incoming request objects.
5. **Database Evolutions**: All schema changes must be versioned Flyway migrations under `src/main/resources/db/migration/` (e.g. `V9__xxx.sql`). Never rely on Hibernate `ddl-auto: update`.
6. **Logging**: Use SLF4J (`@Slf4j`) with parameter tokens (`log.info("Task {} updated by {}", taskId, userId)`). Never use `System.out.println`.
7. **Testing**: Unit tests mock repository/service dependencies. Integration tests inherit from `AbstractIntegrationTest` with PostgreSQL + pgvector Testcontainers.

---

## Common Commands

```bash
# Compile and validate types
mvn compile -DskipTests

# Run full test suite
mvn test

# Run a specific test class
mvn test -Dtest=SprintServiceTest

# Run application locally
mvn spring-boot:run
```
