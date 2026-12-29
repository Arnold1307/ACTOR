package com.actor.integration.rag;

import com.actor.integration.rag.RagSearchRequest;
import com.actor.integration.rag.RagSearchResultDto;
import com.actor.integration.rag.RagService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/search")
    @PreAuthorize("isAuthenticated()")
    public List<RagSearchResultDto> search(@Valid @RequestBody RagSearchRequest req) {
        return ragService.search(req);
    }

    @PostMapping("/reindex/{teamId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> reindex(@PathVariable UUID teamId) {
        ragService.reindex(teamId);
        return ResponseEntity.ok().build();
    }
}
