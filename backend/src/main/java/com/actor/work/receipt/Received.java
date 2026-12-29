package com.actor.work.receipt;

import de.sdlc.contracts.events.Receipt;
import de.sdlc.contracts.events.ReceiptStatus;

public record Received<T>(Receipt receipt, T body) {

    public boolean isDuplicate() {
        return receipt != null && receipt.status() == ReceiptStatus.DUPLICATE;
    }

    public boolean isRejected() {
        return receipt != null && receipt.status() == ReceiptStatus.REJECTED;
    }

    public boolean isAccepted() {
        return receipt != null && receipt.status() == ReceiptStatus.ACCEPTED;
    }
}
