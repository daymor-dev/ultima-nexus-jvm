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

import java.net.URI;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

/**
 * Keeps the subscription registry in a relational table, without blocking.
 *
 * <p>
 * This is the reactive peer of the blocking registry and behaves identically:
 * every statement filters on the tenant column, so one tenant's endpoints stay
 * invisible to another, and the signing secret is exposed only to the delivery
 * pipeline rather than to any consumer-facing read.
 * </p>
 *
 * <p>
 * Reactor types are used internally and converted at the port boundary, which
 * keeps the published contract on {@link Flow.Publisher} while the
 * implementation still composes with the R2DBC client naturally.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookSubscription> subscriptions = store.findAll("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookSubscriptionPort
 * @since  0.9.0
 */
public class R2dbcWebhookSubscriptionStore implements ReactiveWebhookSubscriptionPort {

    /** The projection prefix shared by every read. */
    private static final String SELECT_PREFIX = "SELECT ";

    /** The columns every read projects. */
    private static final String COLUMNS = "id, endpoint, event_types, tenant, active, description, created_at";

    /** The table clause shared by every read. */
    private static final String FROM_SUBSCRIPTION = " FROM webhook_subscription ";

    /** Stores a newly registered endpoint. */
    private static final String INSERT_SQL = "INSERT INTO webhook_subscription "
        + "(id, endpoint, event_types, tenant, secret, active, description, created_at) "
        + "VALUES (:id, :endpoint, :eventTypes, :tenant, :secret, :active, :description, :createdAt)";

    /** Reads one tenant's subscriptions. */
    private static final String SELECT_ALL_SQL
        = SELECT_PREFIX + COLUMNS + FROM_SUBSCRIPTION + "WHERE tenant = :tenant ORDER BY created_at";

    /** Reads one subscription the tenant owns. */
    private static final String SELECT_ONE_SQL
        = SELECT_PREFIX + COLUMNS + FROM_SUBSCRIPTION + "WHERE id = :id AND tenant = :tenant";

    /** Reads the active subscriptions an event may match. */
    private static final String SELECT_ACTIVE_SQL
        = SELECT_PREFIX + COLUMNS + FROM_SUBSCRIPTION + "WHERE tenant = :tenant AND active = TRUE ORDER BY created_at";

    /** Reads a subscription's signing secret. */
    private static final String SELECT_SECRET_SQL = "SELECT secret FROM webhook_subscription WHERE id = :id";

    /** Replaces a subscription's signing secret. */
    private static final String UPDATE_SECRET_SQL
        = "UPDATE webhook_subscription SET secret = :secret WHERE id = :id AND tenant = :tenant";

    /** Removes a subscription the tenant owns. */
    private static final String DELETE_SQL = "DELETE FROM webhook_subscription WHERE id = :id AND tenant = :tenant";

    /** The separator joining the wanted event types into one column. */
    private static final String TYPE_SEPARATOR = ",";

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The bind name of the tenant filter. */
    private static final String TENANT_BIND = "tenant";

    /** The bind name of the subscription identifier. */
    private static final String ID_BIND = "id";

    /** The bind and column name of the delivery URL. */
    private static final String ENDPOINT_BIND = "endpoint";

    /** The bind and column name of the active flag. */
    private static final String ACTIVE_BIND = "active";

    /** The bind and column name of the consumer's label. */
    private static final String DESCRIPTION_BIND = "description";

    /** The bind name of the signing secret. */
    private static final String SECRET_BIND = "secret";

    /** The client the statements run through. */
    private final DatabaseClient databaseClient;

    /** Mints identifiers and signing secrets for new subscriptions. */
    private final WebhookCredentialFactory credentials;

    /** The clock the registration instant is read from. */
    private final Clock clock;

    /**
     * Creates a store over the application's reactive connection factory.
     *
     * @param databaseClient the client the statements run through.
     * @param credentials    mints identifiers and secrets.
     * @param clock          the clock registration instants are read from.
     */
    public R2dbcWebhookSubscriptionStore(
        final DatabaseClient databaseClient, final WebhookCredentialFactory credentials, final Clock clock) {

        this.databaseClient = databaseClient;
        this.credentials = credentials;
        this.clock = clock;
    }

    @Override
    public Flow.Publisher<WebhookRegistration> register(
        final URI endpoint, final List<String> eventTypes, final @Nullable String tenant,
        final @Nullable String description) {

        final String id = credentials.newSubscriptionId();
        final String secret = credentials.newSecret();
        final WebhookSubscription subscription
            = new WebhookSubscription(id, endpoint, eventTypes, tenant, true, description, clock.instant());
        final Mono<WebhookRegistration> stored = databaseClient.sql(INSERT_SQL)
            .bind(ID_BIND, id)
            .bind(ENDPOINT_BIND, endpoint.toString())
            .bind("eventTypes", String.join(TYPE_SEPARATOR, eventTypes))
            .bind(TENANT_BIND, tenantOf(tenant))
            .bind(SECRET_BIND, secret)
            .bind(ACTIVE_BIND, true)
            .bind(DESCRIPTION_BIND, descriptionOf(description))
            .bind("createdAt", LocalDateTime.ofInstant(subscription.createdAt(), ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .thenReturn(new WebhookRegistration(subscription, secret));
        return ReactorFlow.toFlow(stored);
    }

    @Override
    public Flow.Publisher<WebhookSubscription> findAll(final @Nullable String tenant) {

        return ReactorFlow.toFlow(query(SELECT_ALL_SQL, tenant));
    }

    @Override
    public Flow.Publisher<WebhookSubscription> find(final String id, final @Nullable String tenant) {

        final Flux<WebhookSubscription> found = databaseClient.sql(SELECT_ONE_SQL)
            .bind(ID_BIND, id)
            .bind(TENANT_BIND, tenantOf(tenant))
            .fetch()
            .all()
            .map(R2dbcWebhookSubscriptionStore::toSubscription);
        return ReactorFlow.toFlow(found);
    }

    @Override
    public Flow.Publisher<WebhookSubscription> findMatching(final String eventType, final @Nullable String tenant) {

        // Matching is applied after the read rather than in SQL because the wanted types are stored as one column:
        // a LIKE would match "Order.CREATED" inside "Order.CREATED_DRAFT" and deliver events nobody subscribed to.
        return ReactorFlow
            .toFlow(query(SELECT_ACTIVE_SQL, tenant).filter(subscription -> subscription.accepts(eventType)));
    }

    @Override
    public Flow.Publisher<String> secretOf(final String id) {

        final Flux<String> secret = databaseClient.sql(SELECT_SECRET_SQL)
            .bind(ID_BIND, id)
            .fetch()
            .all()
            .map(row -> String.valueOf(row.get(SECRET_BIND)));
        return ReactorFlow.toFlow(secret);
    }

    @Override
    public Flow.Publisher<String> rotateSecret(final String id, final @Nullable String tenant) {

        final String secret = credentials.newSecret();
        final Mono<String> rotated = databaseClient.sql(UPDATE_SECRET_SQL)
            .bind(SECRET_BIND, secret)
            .bind(ID_BIND, id)
            .bind(TENANT_BIND, tenantOf(tenant))
            .fetch()
            .rowsUpdated()
            .filter(rows -> rows > 0)
            .map(rows -> secret);
        return ReactorFlow.toFlow(rotated);
    }

    @Override
    public Flow.Publisher<Boolean> delete(final String id, final @Nullable String tenant) {

        final Mono<Boolean> removed = databaseClient.sql(DELETE_SQL)
            .bind(ID_BIND, id)
            .bind(TENANT_BIND, tenantOf(tenant))
            .fetch()
            .rowsUpdated()
            .map(rows -> rows > 0);
        return ReactorFlow.toFlow(removed);
    }

    private Flux<WebhookSubscription> query(final String sql, final @Nullable String tenant) {

        return databaseClient.sql(sql)
            .bind(TENANT_BIND, tenantOf(tenant))
            .fetch()
            .all()
            .map(R2dbcWebhookSubscriptionStore::toSubscription);
    }

    private static String tenantOf(final @Nullable String tenant) {

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }

    private static String descriptionOf(final @Nullable String description) {

        if (description == null) {

            return "";
        }
        return description;
    }

    private static WebhookSubscription toSubscription(final Map<String, Object> row) {

        final String storedTenant = String.valueOf(row.get(TENANT_BIND));
        return new WebhookSubscription(String.valueOf(row.get(ID_BIND)),
            URI.create(String.valueOf(row.get(ENDPOINT_BIND))), splitTypes(String.valueOf(row.get("event_types"))),
            tenantOrNull(storedTenant), Boolean.TRUE.equals(row.get(ACTIVE_BIND)),
            String.valueOf(row.get(DESCRIPTION_BIND)),
            ((LocalDateTime) row.get("created_at")).toInstant(ZoneOffset.UTC));
    }

    private static @Nullable String tenantOrNull(final String storedTenant) {

        if (NO_TENANT.equals(storedTenant)) {

            return null;
        }
        return storedTenant;
    }

    private static List<String> splitTypes(final String stored) {

        if (stored.isBlank()) {

            return List.of();
        }
        return List.of(stored.split(TYPE_SEPARATOR));
    }
}
