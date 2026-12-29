package com.actor.work.receipt;

import de.sdlc.contracts.events.Receipt;

public class RejectedReceiptException extends RuntimeException {

    private final Receipt receipt;
    private final String code;

    public RejectedReceiptException(Receipt receipt, String code, String message) {
        super(message);
        this.receipt = receipt;
        this.code = code;
    }

    public Receipt getReceipt() {
        return receipt;
    }

    public String getCode() {
        return code;
    }
}
