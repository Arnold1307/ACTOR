package com.actor.integration.rag;

import com.actor.integration.rag.EmbeddingSourceType;
import com.actor.integration.rag.RagSearchRequest;
import com.actor.integration.rag.RagSearchResultDto;
import com.actor.integration.rag.EmbeddingService;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.integration.rag.EmbeddingDocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RagService {

    private final RagContextBuilder ragContextBuilder;
    private final EmbeddingService embeddingService;
    private final EmbeddingDocumentRepository embeddingRepository;

    public RagService(RagContextBuilder ragContextBuilder, EmbeddingService embeddingService,
                      EmbeddingDocumentRepository embeddingRepository) {
        this.ragContextBuilder = ragContextBuilder;
        this.embeddingService = embeddingService;
        this.embeddingRepository = embeddingRepository;
    }

    public List<RagSearchResultDto> search(RagSearchRequest req) {
        float[] queryVector = embeddingService.embed(req.query());
        if (queryVector.length == 0) return List.of();

        List<Object[]> results = embeddingRepository.findSimilar(
                toVectorString(queryVector), req.teamId(), req.limit());

        return results.stream().map(row -> new RagSearchResultDto(
                EmbeddingSourceType.valueOf((String) row[2]),
                (UUID) row[3],
                (String) row[1],
                ((Number) row[6]).doubleValue()
        )).toList();
    }

    public void reindex(UUID teamId) {
        ragContextBuilder.reindexTeam(teamId);
    }

    private static String toVectorString(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
