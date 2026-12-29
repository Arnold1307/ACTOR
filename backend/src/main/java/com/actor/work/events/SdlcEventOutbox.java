package com.actor.work.events;

import com.actor.work.task.TaskColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * WS-25 T4: Transaktionale Outbox für ACTOR-Ereignisse an company-mcp.
 *
 * <p>{@code enqueue*} schreibt den Eintrag in die Transaktion des Aufrufers (Task-Anlage, Freigabe,
 * Review-Übernahme). Scheitert die fachliche Änderung, gibt es kein Ereignis. Das Relay sendet danach.
 * Die event_id steht beim Einreihen fest und geht bei jedem Versuch unverändert mit. Ohne Konfiguration
 * bleiben Einträge PENDING: sichtbar und nicht verloren.
 *
 * <p>Zustände: PENDING → SENDING (Lease) → DELIVERED. HTTP 4xx außer 429 → REJECTED. Wiederholbare
 * Fehler gehen zurück auf PENDING mit Backoff; nach {@link #MAX_ATTEMPTS} Versuchen → FAILED.
 */
@Component
public class SdlcEventOutbox {

    static final int MAX_ATTEMPTS = 5;
    static final int BATCH_SIZE = 10;
    private static final int MAX_BACKOFF_SECONDS = 300;
    private static final Logger LOG = LoggerFactory.getLogger(SdlcEventOutbox.class);

    private final JdbcClient db;
    private final TransactionTemplate transactions;
    private final SdlcEventPublisher publisher;

    public SdlcEventOutbox(JdbcClient db, PlatformTransactionManager transactionManager, SdlcEventPublisher publisher) {
        this.db = db;
        this.transactions = new TransactionTemplate(transactionManager);
        this.publisher = publisher;
    }

    public UUID enqueueTaskCreated(UUID taskId, String title, TaskColumn column) {
        return enqueue(SdlcEventPublisher.TASK_CREATED,
                SdlcEventPublisher.taskCreatedPayload(taskId, title, column));
    }

    public UUID enqueueTaskDone(UUID taskId, List<String> commits, String mergeCommit) {
        return enqueue(SdlcEventPublisher.TASK_DONE,
                SdlcEventPublisher.taskDonePayload(taskId, commits, mergeCommit));
    }

    public UUID enqueueReviewFeedback(UUID taskId, String findingId, String decision, String by) {
        return enqueue(SdlcEventPublisher.REVIEW_FEEDBACK,
                SdlcEventPublisher.reviewFeedbackPayload(taskId, findingId, decision, by));
    }

    public UUID enqueueMergeApproved(UUID taskId, String mergeCommit, String approvedBy) {
        return enqueue(SdlcEventPublisher.MERGE_APPROVED,
                SdlcEventPublisher.mergeApprovedPayload(taskId, mergeCommit, approvedBy));
    }

    /** Reiht ein Ereignis ein. Teilt sich die Transaktion des Aufrufers. */
    @Transactional
    public UUID enqueue(String eventType, Map<String, Object> payload) {
        UUID eventId = UUID.randomUUID();
        String body = publisher.toJson(publisher.envelope(eventId, eventType, payload));
        db.sql("INSERT INTO sdlc_event_outbox(event_id,event_type,body,status,next_attempt_at) "
                        + "VALUES(:id,:type,CAST(:body AS jsonb),'PENDING',now())")
                .param("id", eventId)
                .param("type", eventType)
                .param("body", body)
                .update();
        return eventId;
    }

    @Scheduled(fixedDelayString = "${actor.events.poll-interval:PT5S}")
    public void relay() {
        relayBatch();
    }

    /** Verarbeitet einen Stapel fälliger Einträge. Gibt die Anzahl der beanspruchten Einträge zurück. */
    int relayBatch() {
        if (!publisher.configured()) {
            return 0;
        }
        List<Row> batch = claimBatch();
        for (Row row : batch) {
            deliver(row);
        }
        return batch.size();
    }

    /** Anzahl der Einträge je Status. */
    public Map<String, Long> countByStatus() {
        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        db.sql("SELECT status, count(*) FROM sdlc_event_outbox GROUP BY status ORDER BY status")
                .query((rs, n) -> Map.entry(rs.getString(1), rs.getLong(2)))
                .list()
                .forEach(e -> counts.put(e.getKey(), e.getValue()));
        return counts;
    }

    private List<Row> claimBatch() {
        return transactions.execute(status -> db.sql(
                        "WITH picked AS (SELECT event_id FROM sdlc_event_outbox WHERE "
                                + "(status='PENDING' AND next_attempt_at<=now()) "
                                + "OR (status='SENDING' AND updated_at<now()-interval '2 minutes') "
                                + "ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT " + BATCH_SIZE + ") "
                                + "UPDATE sdlc_event_outbox o SET status='SENDING', attempts=attempts+1, updated_at=now() "
                                + "FROM picked WHERE o.event_id=picked.event_id "
                                + "RETURNING o.event_id, o.body::text AS body, o.attempts")
                .query((rs, n) -> new Row(
                        rs.getObject("event_id", UUID.class),
                        rs.getString("body"),
                        rs.getInt("attempts")))
                .list());
    }

    private void deliver(Row row) {
        try {
            int code = publisher.post(row.eventId(), row.body());
            if (code == 200 || code == 201) {
                db.sql("UPDATE sdlc_event_outbox SET status='DELIVERED', last_error=NULL, updated_at=now() "
                                + "WHERE event_id=:id")
                        .param("id", row.eventId()).update();
            } else if (code >= 400 && code < 500 && code != 429) {
                reject(row, "HTTP " + code);
            } else {
                retry(row, "HTTP " + code);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            retry(row, "InterruptedException");
        } catch (java.io.IOException ex) {
            retry(row, ex.getClass().getSimpleName());
        } catch (RuntimeException ex) {
            retry(row, ex.getClass().getSimpleName());
        }
    }

    private void reject(Row row, String error) {
        db.sql("UPDATE sdlc_event_outbox SET status='REJECTED', last_error=:err, updated_at=now() WHERE event_id=:id")
                .param("err", truncate(error)).param("id", row.eventId()).update();
        publisher.recordUndelivered();
        LOG.error("ACTOR event {} rejected by company-mcp ({})", row.eventId(), error);
    }

    private void retry(Row row, String error) {
        if (row.attempts() >= MAX_ATTEMPTS) {
            db.sql("UPDATE sdlc_event_outbox SET status='FAILED', last_error=:err, updated_at=now() WHERE event_id=:id")
                    .param("err", truncate(error)).param("id", row.eventId()).update();
            publisher.recordUndelivered();
            LOG.error("ACTOR event {} exhausted retries ({})", row.eventId(), error);
            return;
        }
        int delaySeconds = Math.min(MAX_BACKOFF_SECONDS, 1 << Math.min(row.attempts(), 8));
        db.sql("UPDATE sdlc_event_outbox SET status='PENDING', next_attempt_at=now()+(:delay * interval '1 second'), "
                        + "last_error=:err, updated_at=now() WHERE event_id=:id")
                .param("delay", delaySeconds).param("err", truncate(error)).param("id", row.eventId()).update();
    }

    private static String truncate(String value) {
        return value == null ? null : value.substring(0, Math.min(2000, value.length()));
    }

    record Row(UUID eventId, String body, int attempts) {}
}
