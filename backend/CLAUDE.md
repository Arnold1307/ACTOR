# Backend — CLAUDE.md

## Tech

Java 25, Spring Boot 4.2.0, Spring Security + JWT, Spring Data JPA / Hibernate 7, PostgreSQL 16 + pgvector, Flyway 13.11.1, Anthropic Java SDK, Spring AI 2.1.0, springdoc 3.2.1, Jackson 2.22.4 (legacy integrations), jjwt 0.13.0, OkHttp 5.5.1, Maven

**Security-Hinweis:** Alle Security-Regeln (`SecurityConfig`) müssen das Context-Path-Präfix `/api/v1` enthalten. Ohne Präfix greift die Regel nicht und fällt auf `anyRequest().authenticated()` zurück.

## Structure (Domain-Driven Design)

```
backend/src/main/java/com/actor/
├── identity/
│   ├── user/      User, UserRole, UserRepository, UserService, UserController, UserDto, UpdateUserRequest
│   └── auth/      AuthService, AuthController, AuthResponse, LoginRequest, RegisterRequest
├── team/          Team, TeamRepository, TeamService, TeamController, TeamDto, TeamMemberDto, CreateTeamRequest, AddMemberRequest
├── work/
│   ├── sprint/    Sprint, SprintStatus, SprintRepository, SprintService, SprintController, SprintDto, *Request
│   ├── backlog/   Backlog, BacklogRepository, BacklogService, BacklogController, CreateBacklogTaskRequest
│   ├── task/      Task, TaskComment, TaskColumn, TaskPriority, CommentAuthorType, TaskRepository, TaskService, TaskController, TaskDto, *Request
│   └── agent/     Agent, AgentRole, AgentRepository, AgentService, AgentMessageService, CoderAgentService, AgentController, AgentDto, *Request
├── collaboration/
│   ├── message/   Message, MessageRead, MessageRepository, MessageReadRepository, MessageService, MessageController, MessageDto, *Request
│   └── document/  Document, DocumentSourceType, DocumentRepository, DocumentService, DocumentController, DocumentDto, *Request
├── integration/
│   ├── vcs/       VcsConnection, VcsProvider, VcsConnectionRepository, VcsConnectionService, VcsConnectionController, VcsClient, GitHubClient, GitLabClient, VcsClientFactory, FileContent, *Dto
│   ├── mcp/       McpConnection, McpProvider, McpConnectionRepository, McpConnectionService, McpConnectionController, *Dto
│   └── rag/       EmbeddingDocument, EmbeddingSourceType, EmbeddingDocumentRepository, EmbeddingService, RagContextBuilder, RagIndexingService, RagService, RagController, *Dto
├── llm/           LlmClient, AnthropicLlmClient, OpenAiLlmClient, PromptBuilder
└── shared/
    ├── config/    AnthropicConfig, EncryptionConfig, JwtConfig, SecurityConfig, UploadConfig
    ├── security/  JwtAuthenticationFilter, JwtService, TeamSecurity
    ├── exception/ GlobalExceptionHandler, ResourceNotFoundException, UnauthorizedException, VcsIntegrationException
    ├── service/   EncryptionService, FileStorageService, FileController
    └── mapper/    DtoMapper
```

## Key Rules

- DTOs always — never serialize entities
- `@Transactional` on multi-write service methods
- `@PreAuthorize("@teamSecurity.isMember(#teamId)")` for team access
- Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Size`) on all requests
- Flyway migrations only — `ddl-auto: validate`
- SLF4J only — no `System.out.println`
- Tests: Mocks for units, Testcontainers (PostgreSQL + pgvector) for integration

## Config (`application.yml`)

Key env vars: `JWT_SECRET` (256+ bit), `ENCRYPTION_KEY` (AES-256), `ANTHROPIC_API_KEY`, `DB_URL`, `DB_USER`, `DB_PASSWORD`
