package com.actor.work.agent;

import java.util.List;

public record FeatureSummaryDto(
        String prose,
        List<FileSummaryItem> files
) {}
