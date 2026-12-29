package com.actor.work.spec;

import de.sdlc.contracts.factoryspec.FactorySpec;
import de.sdlc.contracts.factoryspec.TicketPlanItem;

import java.util.List;

/**
 * Bildet das geprueften factory-spec/v1-Ergebnis des Vertragspakets auf die ACTOR-Domaene ab.
 */
public final class FactorySpecMapper {

    private FactorySpecMapper() {
    }

    /** ACTOR-interne Sicht auf eine importierte Spec. */
    public record ImportedSpec(
            String format,
            String ref,
            String title,
            int version,
            String state,
            String checksum,
            String goal,
            List<String> nonGoals,
            List<FactorySpecCriterion> acceptanceCriteria,
            String background,
            List<TicketPlanItem> ticketPlan,
            String rawMarkdown
    ) {
    }

    public static ImportedSpec toImported(FactorySpec spec, String rawMarkdown) {
        List<FactorySpecCriterion> criteria = spec.acceptanceCriteria().stream()
                .map(c -> new FactorySpecCriterion(c.id(), c.given(), c.when(), c.then(), c.critical()))
                .toList();
        return new ImportedSpec(
                spec.format(),
                spec.ref(),
                spec.title(),
                spec.version(),
                spec.state(),
                spec.checksum(),
                spec.goal(),
                spec.nonGoals(),
                criteria,
                spec.background(),
                spec.ticketPlan(),
                rawMarkdown
        );
    }
}
