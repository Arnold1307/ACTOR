package com.actor.integration.rag;

import com.actor.integration.rag.EmbeddingSourceType;

import java.util.UUID;

public record RagSearchResultDto(EmbeddingSourceType sourceType, UUID sourceId, String content, double similarity) {}
