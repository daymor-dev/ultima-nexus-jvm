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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryStatement;

/**
 * Keeps every delivery and its attempts in a relational table.
 *
 * <p>
 * A delivery is written down before it is tried, which is what lets the
 * pipeline survive a restart: an attempt in flight when the process dies is
 * still owed afterwards, because the obligation is durable rather than held
 * in memory.
 * </p>
 *
 * <p>
 * A due delivery is claimed before it is attempted, by the statement that
 * selects it — see {@link WebhookDeliveryStatement#CLAIM_DUE} — so several
 * application instances can drain the queue at once without two of them
 * sending the same delivery, and only the claim's holder can record how the
 * attempt went.
 * </p>
 *
 * {@snippet :
 *
 * List<WebhookClaim> due = store.claimDue(now, now.plus(Duration.ofMinutes(2)), 100);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPort
 * @since  0.9.0
 */
public class JdbcWebhookDeliveryStore implements WebhookDeliveryPort {

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The bind and column name of the delivery identifier. */
    private static final String ID = "id";

    /** The bind and column name of the tenant. */
    private static final String TENANT = "tenant";

    /** The bind and column name of the serialized body. */
    private static final String PAYLOAD = "payload";

    /** The bind and column name of the delivery status. */
    private static final String STATUS = "status";

    /** The bind and column name of the attempt count. */
    private static final String ATTEMPTS = "attempts";

    /** The bind name of the claim token. */
    private static final String TOKEN = "token";

    /** The bind name of the current instant. */
    private static final String NOW = "now";

    /** The bind name of the owning subscription. */
    private static final String SUBSCRIPTION_ID = "subscriptionId";

    /** The row count a conditional statement reports when its condition matched nothing. */
    private static final int NOTHING_UPDATED = 0;

    /** The bind name of the last change instant. */
    private static final String UPDATED_AT = "updatedAt";

    /** Maps a result row onto the neutral delivery record. */
    private static final RowMapper<WebhookDelivery> MAPPER = JdbcWebhookDeliveryStore::toDelivery;

    /** The client every statement runs through. */
    private final JdbcClient jdbcClient;

    /** Mints identifiers for new deliveries. */
    private final WebhookCredentialFactory credentials;

    /**
     * Creates a store over the application's data source.
     *
     * @param jdbcClient  the client every statement runs through.
     * @param credentials mints delivery identifiers.
     */
    public JdbcWebhookDeliveryStore(final JdbcClient jdbcClient, final WebhookCredentialFactory credentials) {

        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient");
        this.credentials = Objects.requireNonNull(credentials, "credentials");
    }

    @Override
    @Transactional
    public WebhookDelivery enqueue(final WebhookSubscription subscription, final WebhookEvent event) {

        final WebhookDelivery delivery = WebhookDelivery.pending(credentials.newDeliveryId(), subscription.id(), event);
        withAttempt(jdbcClient.sql(WebhookDeliveryStatement.INSERT.sql()), delivery.attempt()).param(ID, delivery.id())
            .param(SUBSCRIPTION_ID, delivery.subscriptionId())
            .param("eventId", event.id())
            .param("eventType", event.type())
            .param("entityType", event.entityType())
            .param("entityId", event.entityId())
            .param(PAYLOAD, event.payload())
            .param(TENANT, tenantOf(event.tenant()))
            .param("occurredAt", utcOf(event.occurredAt()))
            .param(UPDATED_AT, utcOf(delivery.updatedAt()))
            .update();
        return delivery;
    }

    @Override
    @Transactional
    public List<WebhookClaim> claimDue(final Instant now, final Instant leaseUntil, final int limit) {

        final String token = UUID.randomUUID().toString();
        return jdbcClient.sql(WebhookDeliveryStatement.CLAIM_DUE.sql())
            .param(TOKEN, token)
            .param("leaseUntil", utcOf(leaseUntil))
            .param(NOW, utcOf(now))
            .param("limit", limit)
            .query(MAPPER)
            .list()
            .stream()
            .map(delivery -> new WebhookClaim(delivery, token))
            .toList();
    }

    @Override
    @Transactional
    public boolean finish(final WebhookClaim claim, final WebhookDelivery outcome) {

        return withAttempt(jdbcClient.sql(WebhookDeliveryStatement.FINISH.sql()), outcome.attempt())
            .param(UPDATED_AT, utcOf(outcome.updatedAt()))
            .param(ID, claim.delivery().id())
            .param(TOKEN, claim.token())
            .update()
            > NOTHING_UPDATED;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebhookDelivery> findBySubscription(final String subscriptionId, final @Nullable String tenant) {

        return jdbcClient.sql(WebhookDeliveryStatement.FIND_BY_SUBSCRIPTION.sql())
            .param(SUBSCRIPTION_ID, subscriptionId)
            .param(TENANT, tenantOf(tenant))
            .query(MAPPER)
            .list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebhookDelivery> find(final String id, final @Nullable String tenant) {

        return jdbcClient.sql(WebhookDeliveryStatement.FIND.sql())
            .param(ID, id)
            .param(TENANT, tenantOf(tenant))
            .query(MAPPER)
            .optional();
    }

    @Override
    @Transactional
    public Optional<WebhookDelivery> replay(final String id, final @Nullable String tenant) {

        return find(id, tenant).map(found -> requeue(found, tenant));
    }

    private WebhookDelivery requeue(final WebhookDelivery found, final @Nullable String tenant) {

        final WebhookDelivery requeued = found.requeued();
        final int updated = withAttempt(jdbcClient.sql(WebhookDeliveryStatement.REQUEUE.sql()), requeued.attempt())
            .param(UPDATED_AT, utcOf(requeued.updatedAt()))
            .param(ID, found.id())
            .param(TENANT, tenantOf(tenant))
            .param(NOW, utcOf(requeued.updatedAt()))
            .update();

        if (updated == NOTHING_UPDATED) {

            // A drainer is attempting it right now; that attempt decides what happens next.
            return found;
        }
        return requeued;
    }

    private static
        JdbcClient.StatementSpec withAttempt(final JdbcClient.StatementSpec spec, final WebhookAttempt attempt) {

        return spec.param(STATUS, attempt.status().name())
            .param(ATTEMPTS, attempt.count())
            .param("nextAttemptAt", timestampOf(attempt.nextAttemptAt()), Types.TIMESTAMP)
            .param("lastStatusCode", attempt.statusCode(), Types.INTEGER)
            .param("lastError", attempt.error(), Types.VARCHAR);
    }

    private static String tenantOf(final @Nullable String tenant) {

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }

    private static LocalDateTime utcOf(final Instant instant) {

        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static @Nullable LocalDateTime timestampOf(final @Nullable Instant instant) {

        if (instant == null) {

            return null;
        }
        return utcOf(instant);
    }

    private static Instant requiredInstant(final ResultSet rs, final String column) throws SQLException {

        return Objects.requireNonNull(rs.getObject(column, LocalDateTime.class), column).toInstant(ZoneOffset.UTC);
    }

    private static @Nullable Instant nextAttemptOf(final ResultSet rs) throws SQLException {

        final LocalDateTime nextAttempt = rs.getObject("next_attempt_at", LocalDateTime.class);

        if (nextAttempt == null) {

            return null;
        }
        // The schedule columns are stored without a zone, so a read value is interpreted as UTC — the same zone
        // every delivery instant is stamped in.
        return nextAttempt.toInstant(ZoneOffset.UTC);
    }

    // rowNum is unused: RowMapper's contract passes it, but a delivery is fully described by its own row.
    @SuppressWarnings("PMD.UnusedFormalParameter")
    private static WebhookDelivery toDelivery(final ResultSet rs, final int rowNum) throws SQLException {

        final String storedTenant = rs.getString(TENANT);
        final String tenant;

        if (NO_TENANT.equals(storedTenant)) {

            tenant = null;
        } else {

            tenant = storedTenant;
        }
        final WebhookEvent event = new WebhookEvent(rs.getString("event_id"), rs.getString("event_type"),
            EntityRef.of(rs.getString("entity_type"), rs.getString("entity_id")), rs.getString(PAYLOAD), tenant,
            requiredInstant(rs, "occurred_at"));
        final Instant nextAttemptAt = nextAttemptOf(rs);
        final int rawStatusCode = rs.getInt("last_status_code");
        // wasNull() reports on the LAST column read, so the null check has to happen here rather than after the
        // following getString — otherwise an unreachable endpoint's absent status would be read back as 0.
        final Integer statusCode;

        if (rs.wasNull()) {

            statusCode = null;
        } else {

            statusCode = rawStatusCode;
        }
        final WebhookAttempt attempt = new WebhookAttempt(WebhookDeliveryStatus.valueOf(rs.getString(STATUS)),
            rs.getInt(ATTEMPTS), nextAttemptAt, statusCode, rs.getString("last_error"));
        return new WebhookDelivery(rs.getString(ID), rs.getString("subscription_id"), event, attempt,
            requiredInstant(rs, "updated_at"));
    }
}
