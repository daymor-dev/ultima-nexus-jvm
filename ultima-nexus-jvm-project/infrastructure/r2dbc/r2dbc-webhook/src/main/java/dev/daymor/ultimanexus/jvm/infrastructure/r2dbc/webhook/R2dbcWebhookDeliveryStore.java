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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryStatement;

/**
 * Records every delivery and its attempts without blocking.
 *
 * <p>
 * The reactive peer of the blocking delivery record, with the same durability
 * guarantee: a delivery is written down before it is tried, so an attempt in
 * flight when the process dies is still owed when it comes back.
 * </p>
 *
 * <p>
 * Due deliveries are claimed by the same statement as the blocking store's —
 * see {@link WebhookDeliveryStatement#CLAIM_DUE} — so several instances can
 * drain concurrently without two of them sending the same delivery, and only
 * the claim's holder can record how the attempt went.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookClaim> due = store.claimDue(now, now.plus(Duration.ofMinutes(2)), 100);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookDeliveryPort
 * @since  0.9.0
 */
public class R2dbcWebhookDeliveryStore implements ReactiveWebhookDeliveryPort {

    /** The bind name of the claim token. */
    private static final String TOKEN = "token";

    /** The bind name of the current instant. */
    private static final String NOW = "now";

    /** The row count a conditional statement reports when its condition matched nothing. */
    private static final long NOTHING_UPDATED = 0L;

    /** The bind name of the tenant. */
    private static final String TENANT = "tenant";

    /** The bind name of the delivery identifier. */
    private static final String ID = "id";

    /** The bind name of the last change instant. */
    private static final String UPDATED_AT = "updatedAt";

    /** The bind name of the owning subscription. */
    private static final String SUBSCRIPTION_ID = "subscriptionId";

    /** The client the statements run through. */
    private final DatabaseClient databaseClient;

    /** Mints identifiers for new deliveries. */
    private final WebhookCredentialFactory credentials;

    /**
     * Creates a store over the application's reactive connection factory.
     *
     * @param databaseClient the client the statements run through.
     * @param credentials    mints delivery identifiers.
     */
    public R2dbcWebhookDeliveryStore(final DatabaseClient databaseClient, final WebhookCredentialFactory credentials) {

        this.databaseClient = databaseClient;
        this.credentials = credentials;
    }

    @Override
    public Flow.Publisher<WebhookDelivery> enqueue(final WebhookSubscription subscription, final WebhookEvent event) {

        final WebhookDelivery delivery = WebhookDelivery.pending(credentials.newDeliveryId(), subscription.id(), event);
        final WebhookAttempt attempt = delivery.attempt();
        final DatabaseClient.GenericExecuteSpec insert = databaseClient.sql(WebhookDeliveryStatement.INSERT.sql())
            .bind(ID, delivery.id())
            .bind(SUBSCRIPTION_ID, delivery.subscriptionId())
            .bind("eventId", event.id())
            .bind("eventType", event.type())
            .bind("entityType", event.entityType())
            .bind("entityId", event.entityId())
            .bind("payload", event.payload())
            .bind(TENANT, R2dbcWebhookDeliveryRows.tenantOf(event.tenant()))
            .bind("occurredAt", R2dbcWebhookDeliveryRows.utcOf(event.occurredAt()))
            .bind(UPDATED_AT, R2dbcWebhookDeliveryRows.utcOf(delivery.updatedAt()));
        final Mono<WebhookDelivery> stored
            = R2dbcWebhookDeliveryRows.bindAttempt(insert, attempt).fetch().rowsUpdated().thenReturn(delivery);
        return ReactorFlow.toFlow(stored);
    }

    @Override
    public Flow.Publisher<WebhookClaim> claimDue(final Instant now, final Instant leaseUntil, final int limit) {

        // Deferred so every subscription claims under a token of its own: a re-subscribed claim sharing the
        // previous one's token could finish rows the earlier claim still holds.
        return ReactorFlow.toFlow(Flux.defer(() -> claim(UUID.randomUUID().toString(), now, leaseUntil, limit)));
    }

    private Flux<WebhookClaim> claim(final String token, final Instant now, final Instant leaseUntil, final int limit) {

        return databaseClient.sql(WebhookDeliveryStatement.CLAIM_DUE.sql())
            .bind(TOKEN, token)
            .bind("leaseUntil", R2dbcWebhookDeliveryRows.utcOf(leaseUntil))
            .bind(NOW, R2dbcWebhookDeliveryRows.utcOf(now))
            .bind("limit", limit)
            .fetch()
            .all()
            .map(row -> new WebhookClaim(R2dbcWebhookDeliveryRows.toDelivery(row), token));
    }

    @Override
    public Flow.Publisher<Boolean> finish(final WebhookClaim claim, final WebhookDelivery outcome) {

        final DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(WebhookDeliveryStatement.FINISH.sql())
            .bind(UPDATED_AT, R2dbcWebhookDeliveryRows.utcOf(outcome.updatedAt()))
            .bind(ID, claim.delivery().id())
            .bind(TOKEN, claim.token());
        final Mono<Boolean> finished = R2dbcWebhookDeliveryRows.bindAttempt(spec, outcome.attempt())
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > NOTHING_UPDATED);
        return ReactorFlow.toFlow(finished);
    }

    @Override
    public
        Flow.Publisher<WebhookDelivery> findBySubscription(final String subscriptionId, final @Nullable String tenant) {

        final Flux<WebhookDelivery> found = databaseClient.sql(WebhookDeliveryStatement.FIND_BY_SUBSCRIPTION.sql())
            .bind(SUBSCRIPTION_ID, subscriptionId)
            .bind(TENANT, R2dbcWebhookDeliveryRows.tenantOf(tenant))
            .fetch()
            .all()
            .map(R2dbcWebhookDeliveryRows::toDelivery);
        return ReactorFlow.toFlow(found);
    }

    @Override
    public Flow.Publisher<WebhookDelivery> find(final String id, final @Nullable String tenant) {

        return ReactorFlow.toFlow(readOne(id, tenant));
    }

    @Override
    public Flow.Publisher<WebhookDelivery> replay(final String id, final @Nullable String tenant) {

        final Mono<WebhookDelivery> replayed = readOne(id, tenant).next().flatMap(found -> requeue(found, tenant));
        return ReactorFlow.toFlow(replayed);
    }

    private Mono<WebhookDelivery> requeue(final WebhookDelivery found, final @Nullable String tenant) {

        final WebhookDelivery requeued = found.requeued();
        final DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(WebhookDeliveryStatement.REQUEUE.sql())
            .bind(UPDATED_AT, R2dbcWebhookDeliveryRows.utcOf(requeued.updatedAt()))
            .bind(ID, found.id())
            .bind(TENANT, R2dbcWebhookDeliveryRows.tenantOf(tenant))
            .bind(NOW, R2dbcWebhookDeliveryRows.utcOf(requeued.updatedAt()));
        // A drainer attempting the delivery right now keeps it: that attempt decides what happens next.
        return R2dbcWebhookDeliveryRows.bindAttempt(spec, requeued.attempt())
            .fetch()
            .rowsUpdated()
            .map(updated -> requeuedOrFound(updated, requeued, found));
    }

    private static WebhookDelivery requeuedOrFound(
        final long updated, final WebhookDelivery requeued, final WebhookDelivery found) {

        if (updated > NOTHING_UPDATED) {

            return requeued;
        }
        return found;
    }

    private Flux<WebhookDelivery> readOne(final String id, final @Nullable String tenant) {

        return databaseClient.sql(WebhookDeliveryStatement.FIND.sql())
            .bind(ID, id)
            .bind(TENANT, R2dbcWebhookDeliveryRows.tenantOf(tenant))
            .fetch()
            .all()
            .map(R2dbcWebhookDeliveryRows::toDelivery);
    }
}
