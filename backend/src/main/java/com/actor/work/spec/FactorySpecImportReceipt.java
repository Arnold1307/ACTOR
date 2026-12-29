package com.actor.work.spec;

import java.util.UUID;

public record FactorySpecImportReceipt(UUID taskId, UUID documentId, int subtaskCount) {}
