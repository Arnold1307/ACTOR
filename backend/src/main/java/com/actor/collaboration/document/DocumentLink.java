package com.actor.collaboration.document;

import jakarta.persistence.*;

@Entity
@Table(name = "document_links")
public class DocumentLink {

    @EmbeddedId
    private DocumentLinkId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("sourceDocId")
    @JoinColumn(name = "source_doc_id")
    private Document sourceDoc;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("targetDocId")
    @JoinColumn(name = "target_doc_id")
    private Document targetDoc;

    @Column(name = "link_text")
    private String linkText;

    public DocumentLink() {}

    public DocumentLink(Document source, Document target, String linkText) {
        this.id = new DocumentLinkId(source.getId(), target.getId());
        this.sourceDoc = source;
        this.targetDoc = target;
        this.linkText = linkText;
    }

    public DocumentLinkId getId() { return id; }
    public Document getSourceDoc() { return sourceDoc; }
    public Document getTargetDoc() { return targetDoc; }
    public String getLinkText() { return linkText; }
}
