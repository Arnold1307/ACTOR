package com.actor.work.task;

public record RunPipelineRequest(TaskColumn startColumn, TaskColumn stopBefore) {}
