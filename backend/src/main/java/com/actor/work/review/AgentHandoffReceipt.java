package com.actor.work.review;

import java.util.UUID;

record AgentHandoffReceipt(
        UUID id,
        UUID taskId,
        UUID commentId,
        UUID resultId,
        int findingsCount
) {}
