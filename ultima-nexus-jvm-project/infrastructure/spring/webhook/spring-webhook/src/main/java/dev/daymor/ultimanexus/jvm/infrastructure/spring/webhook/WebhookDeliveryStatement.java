/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

/**
 * The statements every webhook delivery store runs, one per transition.
 *
 * <p>
 * Shared by the relational and the reactive store, which both bind named
 * parameters, so the two stacks cannot drift into different transitions over
 * the same table. Each transition is a single conditional statement: the
 * condition a drainer would otherwise check in Java — still due, still held
 * under this claim — is in the {@code WHERE}, so the database decides a race
 * once and a stale decision is never written.
 * </p>
 *
 * <p>
 * A drainer claims a delivery before attempting it: the claim stamps a token
 * and a lease on the row in the statement that selects it. Only the current
 * token can record the outcome, and a lapsed lease makes the row claimable
 * again — so no delivery is sent by two drainers at once, and a drainer that
 * stopped mid-attempt does not strand its deliveries.
 * </p>
 *
 * {@snippet :
 *
 * databaseClient.sql(WebhookDeliveryStatement.CLAIM_DUE.sql()).bind("token", token);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSchemaScript
 * @since  0.9.0
 */
public enum WebhookDeliveryStatement {

    /** Records a delivery owed to a subscription. */
    INSERT(
        "INSERT INTO webhook_delivery ("
            + Fragments.COLUMNS
            + ") VALUES (:id, :subscriptionId, :eventId, "
            + ":eventType, :entityType, :entityId, :payload, :tenant, :occurredAt, :status, :attempts, "
            + ":nextAttemptAt, :lastStatusCode, :lastError, :updatedAt)"),

    /**
     * Claims up to {@code :limit} due deliveries, oldest due first.
     *
     * <p>
     * {@code FOR UPDATE SKIP LOCKED} makes two drainers claiming at once take
     * different rows instead of waiting on each other, and stamping the token
     * in the same statement is what keeps the row claimed once the statement
     * commits. A row whose lease lapsed is due again; that lapsed claim counts
     * as an attempt, so a delivery that keeps stopping its drainer eventually
     * exhausts its budget instead of being retried forever.
     * </p>
     */
    CLAIM_DUE(
        Fragments.UPDATE
            + "claim_token = :token, claimed_until = :leaseUntil, "
            + "attempts = attempts + CASE WHEN claim_token IS NULL THEN 0 ELSE 1 END "
            + "WHERE id IN (SELECT d.id FROM webhook_delivery d WHERE d.status IN ('PENDING', 'FAILED') "
            + "AND d.next_attempt_at <= :now AND (d.claim_token IS NULL OR d.claimed_until < :now) "
            + "ORDER BY d.next_attempt_at LIMIT :limit FOR UPDATE SKIP LOCKED) RETURNING "
            + Fragments.COLUMNS),

    /** Records a claimed attempt's outcome, only while the claim is still the one held. */
    FINISH(Fragments.UPDATE + Fragments.OUTCOME + " WHERE id = :id AND claim_token = :token"),

    /**
     * Makes a tenant's delivery due again with the given attempt state,
     * unless a drainer holds a live claim on it.
     */
    REQUEUE(
        Fragments.UPDATE
            + Fragments.OUTCOME
            + " WHERE id = :id AND tenant = :tenant AND (claim_token IS NULL OR claimed_until < :now)"),

    /** Reads one tenant's deliveries for a subscription, most recent first. */
    FIND_BY_SUBSCRIPTION(
        Fragments.SELECT + "WHERE subscription_id = :subscriptionId AND tenant = :tenant ORDER BY updated_at DESC"),

    /** Reads one delivery the tenant owns. */
    FIND(Fragments.SELECT + "WHERE id = :id AND tenant = :tenant");

    /** The statement's SQL, with named parameters. */
    private final String statement;

    WebhookDeliveryStatement(final String statement) {

        this.statement = statement;
    }

    /**
     * Returns the statement's SQL, with named parameters.
     *
     * {@snippet :
     *
     * jdbcClient.sql(WebhookDeliveryStatement.FIND.sql()).param("id", deliveryId);
     * }
     *
     * @return the SQL.
     */
    public String sql() {

        return statement;
    }

    /**
     * The fragments the statements are assembled from.
     */
    private static final class Fragments {

        /** The columns every read projects, in the order the stores map them. */
        static final String COLUMNS = "id, subscription_id, event_id, event_type, entity_type, entity_id, payload, "
            + "tenant, occurred_at, status, attempts, next_attempt_at, last_status_code, last_error, updated_at";

        /** The projection prefix every read shares. */
        static final String SELECT = "SELECT " + COLUMNS + " FROM webhook_delivery ";

        /** The start of every statement that changes a delivery. */
        static final String UPDATE = "UPDATE webhook_delivery SET ";

        /** Writes an attempt's outcome and releases any claim, as finishing and replaying both do. */
        static final String OUTCOME = "status = :status, attempts = :attempts, next_attempt_at = :nextAttemptAt, "
            + "last_status_code = :lastStatusCode, last_error = :lastError, updated_at = :updatedAt, "
            + "claim_token = NULL, claimed_until = NULL";
    }
}
