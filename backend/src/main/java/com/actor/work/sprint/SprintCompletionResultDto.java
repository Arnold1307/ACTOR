package com.actor.work.sprint;

import com.actor.collaboration.document.DocumentDto;

public record SprintCompletionResultDto(SprintDto sprint, DocumentDto retroDocument) {}
