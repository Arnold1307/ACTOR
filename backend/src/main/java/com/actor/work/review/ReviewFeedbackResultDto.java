package com.actor.work.review;

import de.sdlc.contracts.events.Receipt;
import de.sdlc.contracts.events.ReceiptStatus;

import java.util.List;
import java.util.UUID;

public record ReviewFeedbackResultDto(
        UUID taskId,
        int findingsCount,
        UUID commentId,
        UUID resultId,
        String status,
        String summary,
        UUID receiptId,
        boolean duplicate,
        String disposition,
        List<String> rejectedFindings,
        Receipt receipt
) {
    public ReviewFeedbackResultDto {
        rejectedFindings = rejectedFindings == null ? List.of() : List.copyOf(rejectedFindings);
    }

    public ReviewFeedbackResultDto(
            UUID taskId,
            int findingsCount,
            UUID commentId,
            UUID resultId,
            String status,
            String summary,
            UUID receiptId,
            boolean duplicate,
            String disposition,
            List<String> rejectedFindings
    ) {
        this(taskId, findingsCount, commentId, resultId, status, summary, receiptId, duplicate, disposition, rejectedFindings, null);
    }

    public ReviewFeedbackResultDto withReceipt(Receipt receipt) {
        return new ReviewFeedbackResultDto(
                taskId, findingsCount, commentId, resultId, status, summary, receiptId,
                receipt != null && receipt.status() == ReceiptStatus.DUPLICATE ? true : duplicate,
                disposition, rejectedFindings, receipt
        );
    }
}
