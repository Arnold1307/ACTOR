package com.actor.work.backlog;

import java.util.List;

public record JiraImportResult(int imported, int skipped, List<String> importedKeys) {}
