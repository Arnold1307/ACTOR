package com.actor.integration.mcp;

import com.actor.shared.service.EncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class McpProviderExtensionTest {

    @Mock
    private EncryptionService encryptionService;

    private McpToolExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new McpToolExecutor(encryptionService);
    }

    @Test
    @DisplayName("McpProvider contains COMPANY_MCP and COMPANY_BRAIN")
    void mcpProvider_containsNewProviders() {
        assertThat(McpProvider.valueOf("COMPANY_MCP")).isEqualTo(McpProvider.COMPANY_MCP);
        assertThat(McpProvider.valueOf("COMPANY_BRAIN")).isEqualTo(McpProvider.COMPANY_BRAIN);
    }

    @Test
    @DisplayName("buildDefinitions provides company-mcp tools")
    void buildDefinitions_companyMcp() {
        McpConnection conn = new McpConnection();
        conn.setId(UUID.randomUUID());
        conn.setProvider(McpProvider.COMPANY_MCP);
        conn.setActive(true);
        conn.setServerUrl("http://localhost:8080");

        List<McpToolDefinition> defs = executor.buildDefinitions(List.of(conn));

        assertThat(defs).extracting(McpToolDefinition::name)
                .contains("company_skill_search", "company_load_skill");
    }

    @Test
    @DisplayName("buildDefinitions provides company-brain tools")
    void buildDefinitions_companyBrain() {
        McpConnection conn = new McpConnection();
        conn.setId(UUID.randomUUID());
        conn.setProvider(McpProvider.COMPANY_BRAIN);
        conn.setActive(true);
        conn.setServerUrl("http://localhost:3000");

        List<McpToolDefinition> defs = executor.buildDefinitions(List.of(conn));

        assertThat(defs).extracting(McpToolDefinition::name)
                .containsExactly("brain_search", "brain_resolve_wiki_ref", "brain_read_document", "brain_list_projects",
                        "brain_context_for_files");
    }

    @Test
    @DisplayName("execute routes brain_ tools to the company-brain connection")
    void execute_brainToolNeedsCompanyBrainConnection() {
        String result = executor.execute("brain_search", "{\"query\":\"retry\"}", List.of());
        assertThat(result).contains("COMPANY_BRAIN");
    }

    @Test
    @DisplayName("execute routes unknown tool gracefully")
    void execute_unknownTool() {
        String result = executor.execute("invalid_tool", "{}", List.of());
        assertThat(result).contains("Unbekanntes Tool");
    }
}
