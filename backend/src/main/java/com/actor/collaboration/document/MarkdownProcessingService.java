package com.actor.collaboration.document;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Processes Markdown content using Spring AI MarkdownDocumentReaderConfig for
 * section-based chunking and extracts wiki-style [[Title]] cross-document links.
 */
@Service
public class MarkdownProcessingService {

    // [[Title]] or [[Title|Display Text]]
    private static final Pattern WIKI_LINK = Pattern.compile(
        "\\[\\[([^\\]|]+?)(?:\\|([^\\]]+?))?\\]\\]"
    );

    // [Display](doc://uuid)
    private static final Pattern DOC_LINK = Pattern.compile(
        "\\[([^\\]]+)\\]\\(doc://([0-9a-f\\-]{36})\\)"
    );

    /**
     * Splits Markdown into indexed chunks using Spring AI MarkdownDocumentReaderConfig.
     * Each H1/H2/H3 section and horizontal-rule boundary becomes a separate chunk.
     */
    public List<ContentChunk> toChunks(String markdownContent) {
        if (markdownContent == null || markdownContent.isBlank()) {
            return List.of(new ContentChunk("", "", 0));
        }

        MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
            .withHorizontalRuleCreateDocument(true)
            .withIncludeCodeBlock(true)
            .withIncludeBlockquote(true)
            .build();

        ByteArrayResource resource = new ByteArrayResource(
            markdownContent.getBytes(StandardCharsets.UTF_8)
        );
        MarkdownDocumentReader reader = new MarkdownDocumentReader(resource, config);

        List<Document> springDocs = reader.get();
        if (springDocs.isEmpty()) {
            return List.of(new ContentChunk(markdownContent, "", 0));
        }

        List<ContentChunk> chunks = new ArrayList<>(springDocs.size());
        for (int i = 0; i < springDocs.size(); i++) {
            Document d = springDocs.get(i);
            String section = (String) d.getMetadata().getOrDefault("section", "");
            chunks.add(new ContentChunk(d.getFormattedContent(), section, i));
        }
        return chunks;
    }

    /**
     * Extracts the referenced document titles from [[Title]] patterns in Markdown.
     */
    public List<String> extractWikiLinkTitles(String content) {
        if (content == null) return List.of();
        List<String> titles = new ArrayList<>();
        Matcher m = WIKI_LINK.matcher(content);
        while (m.find()) titles.add(m.group(1).trim());
        return titles.stream().distinct().toList();
    }

    /**
     * Replaces [[Title]] and [[Title|Display]] with [Display](doc://UUID) where the
     * title maps to a known document. Unresolvable references are left as-is.
     */
    public String resolveWikiLinks(String content, Map<String, UUID> titleToId) {
        if (content == null) return null;
        return WIKI_LINK.matcher(content).replaceAll(mr -> {
            String title = mr.group(1).trim();
            String display = mr.group(2) != null ? mr.group(2).trim() : title;
            UUID id = titleToId.get(title.toLowerCase());
            if (id != null) {
                return Matcher.quoteReplacement("[" + display + "](doc://" + id + ")");
            }
            return Matcher.quoteReplacement(mr.group(0));
        });
    }

    /**
     * Extracts target document UUIDs from [text](doc://UUID) links already in the content.
     */
    public List<UUID> extractDocLinks(String content) {
        if (content == null) return List.of();
        List<UUID> ids = new ArrayList<>();
        Matcher m = DOC_LINK.matcher(content);
        while (m.find()) {
            try {
                ids.add(UUID.fromString(m.group(2)));
            } catch (IllegalArgumentException ignored) {}
        }
        return ids.stream().distinct().toList();
    }
}
