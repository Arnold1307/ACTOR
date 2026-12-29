package com.actor.work.spec;

import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;

import de.sdlc.contracts.events.Receipt;

import java.util.UUID;

public record FactorySpecImportResponse(
        UUID taskId,
        UUID documentId,
        String ref,
        String title,
        int criteriaCount,
        String checksum,
        String taskTitle,
        TaskPriority priority,
        TaskColumn column,
        int subtaskCount,
        boolean duplicate,
        Receipt receipt
) {
    public FactorySpecImportResponse(
            UUID taskId,
            UUID documentId,
            String ref,
            String title,
            int criteriaCount,
            String checksum,
            String taskTitle,
            TaskPriority priority,
            TaskColumn column,
            int subtaskCount,
            boolean duplicate
    ) {
        this(taskId, documentId, ref, title, criteriaCount, checksum, taskTitle, priority, column, subtaskCount, duplicate, null);
    }

    public FactorySpecImportResponse(
            UUID taskId,
            UUID documentId,
            String ref,
            String title,
            int criteriaCount,
            String checksum,
            String taskTitle,
            TaskPriority priority,
            TaskColumn column
    ) {
        this(taskId, documentId, ref, title, criteriaCount, checksum, taskTitle, priority, column, 0, false, null);
    }

    public FactorySpecImportResponse withReceipt(Receipt receipt) {
        return new FactorySpecImportResponse(
                taskId, documentId, ref, title, criteriaCount, checksum,
                taskTitle, priority, column, subtaskCount, duplicate, receipt
        );
    }
}
