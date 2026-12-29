package com.actor.collaboration.document;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class DocumentLinkId implements Serializable {

    @Column(name = "source_doc_id")
    private UUID sourceDocId;

    @Column(name = "target_doc_id")
    private UUID targetDocId;

    public DocumentLinkId() {}

    public DocumentLinkId(UUID sourceDocId, UUID targetDocId) {
        this.sourceDocId = sourceDocId;
        this.targetDocId = targetDocId;
    }

    public UUID getSourceDocId() { return sourceDocId; }
    public UUID getTargetDocId() { return targetDocId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DocumentLinkId that)) return false;
        return Objects.equals(sourceDocId, that.sourceDocId)
            && Objects.equals(targetDocId, that.targetDocId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sourceDocId, targetDocId);
    }
}
