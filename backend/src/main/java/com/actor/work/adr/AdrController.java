package com.actor.work.adr;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/adrs")
@Tag(name = "Architecture Decision Records", description = "Export von standardisierten ADRs (docs/adrs/ADR-xxx.md)")
public class AdrController {

    private final AdrExportService adrExportService;

    public AdrController(AdrExportService adrExportService) {
        this.adrExportService = adrExportService;
    }

    @PostMapping("/export/{taskId}")
    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @Operation(summary = "Exportiert die Architekturentscheidung eines Tasks als Markdown-ADR")
    public ResponseEntity<Map<String, String>> exportAdrForTask(@PathVariable UUID taskId) {
        Path exportedPath = adrExportService.exportAdrForTask(taskId);
        return ResponseEntity.ok(Map.of(
                "taskId", taskId.toString(),
                "path", exportedPath.toString()
        ));
    }

    @PostMapping("/export-all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportiert alle Architekturentscheidungen als Markdown-ADRs")
    public ResponseEntity<Map<String, Object>> exportAllAdrs() {
        List<Path> paths = adrExportService.exportAllAdrs(AdrExportService.DEFAULT_ADR_DIR);
        return ResponseEntity.ok(Map.of(
                "count", paths.size(),
                "paths", paths.stream().map(Path::toString).toList()
        ));
    }
}
