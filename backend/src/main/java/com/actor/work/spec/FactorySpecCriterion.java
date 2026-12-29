package com.actor.work.spec;

public record FactorySpecCriterion(
        String id,
        String given,
        String when,
        String then,
        boolean critical
) {
    public String formatted() {
        StringBuilder sb = new StringBuilder();
        sb.append("### ").append(id).append("\n");
        sb.append("- **Gegeben** ").append(given).append("\n");
        sb.append("- **Wenn** ").append(when).append("\n");
        sb.append("- **Dann** ").append(then).append("\n");
        if (critical) {
            sb.append("- **Kritisch** ja\n");
        }
        return sb.toString().trim();
    }
}
