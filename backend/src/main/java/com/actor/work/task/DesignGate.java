package com.actor.work.task;

/** Ohne Architektur-/Design-Freigabe kommt keine Task in die Spalte CODER. */
public final class DesignGate {

    private DesignGate() {}

    /** Eine neue Task kann noch keine Freigabe haben und darf deshalb nicht in CODER beginnen. */
    public static void requireNoDirectCoderEntry(TaskColumn column) {
        if (column == TaskColumn.CODER) throw missingApproval();
    }

    static IllegalStateException missingApproval() {
        return new IllegalStateException("Design-Freigabe erforderlich: Vor dem Wechsel zu CODER muss eine Architektur-/Design-Freigabe vorliegen (AgentRole.ARCHITECT).");
    }
}
