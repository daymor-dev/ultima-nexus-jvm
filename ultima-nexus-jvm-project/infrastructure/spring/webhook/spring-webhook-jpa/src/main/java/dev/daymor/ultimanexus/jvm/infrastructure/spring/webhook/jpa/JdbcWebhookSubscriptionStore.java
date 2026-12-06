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

import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

/**
 * Keeps the managed-webhook subscription registry in a relational table.
 *
 * <p>
 * Every statement filters on the tenant column. That is the isolation
 * boundary rather than a convenience: a consumer must never read, modify or
 * receive deliveries for another tenant's endpoint, and putting the tenant in
 * the {@code WHERE} clause of each statement makes it impossible for a caller
 * to forget it.
 * </p>
 *
 * <p>
 * The signing secret is stored on the row but is never returned by the
 * consumer-facing reads — only {@link #secretOf(String)}, which the delivery
 * pipeline uses to sign an attempt, exposes it. That keeps the registry's own
 * responses free of a value that is meant to be disclosed exactly once.
 * </p>
 *
 * {@snippet :
 *
 * WebhookRegistration registration = store.register(endpoint, List.of("Order.CREATED"), "acme", null);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscriptionPort
 * @since  0.9.0
 */
public class JdbcWebhookSubscriptionStore implements WebhookSubscriptionPort {

    /** The projection prefix shared by every read. */
    private static final String SELECT_PREFIX = "SELECT ";

    /** The columns every read projects, in the mapper's order. */
    private static final String COLUMNS = "id, endpoint, event_types, tenant, active, description, created_at";

    /** Stores a newly registered endpoint. */
    private static final String INSERT_SQL = "INSERT INTO webhook_subscription "
        + "(id, endpoint, event_types, tenant, secret, active, description, created_at) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

    /** Reads one tenant's subscriptions. */
    private static final String SELECT_ALL_SQL
        = SELECT_PREFIX + COLUMNS + " FROM webhook_subscription WHERE tenant = ? ORDER BY created_at";

    /** Reads one subscription the tenant owns. */
    private static final String SELECT_ONE_SQL
        = SELECT_PREFIX + COLUMNS + " FROM webhook_subscription WHERE id = ? AND tenant = ?";

    /** Reads the active subscriptions an event may match. */
    private static final String SELECT_ACTIVE_SQL
        = SELECT_PREFIX + COLUMNS + " FROM webhook_subscription WHERE tenant = ? AND active = TRUE ORDER BY created_at";

    /** Reads a subscription's signing secret. */
    private static final String SELECT_SECRET_SQL = "SELECT secret FROM webhook_subscription WHERE id = ?";

    /** Replaces a subscription's signing secret. */
    private static final String UPDATE_SECRET_SQL
        = "UPDATE webhook_subscription SET secret = ? WHERE id = ? AND tenant = ?";

    /** Removes a subscription the tenant owns. */
    private static final String DELETE_SQL = "DELETE FROM webhook_subscription WHERE id = ? AND tenant = ?";

    /** The separator joining the wanted event types into one column. */
    private static final String TYPE_SEPARATOR = ",";

    /** The column holding a subscription's registration instant. */
    private static final String CREATED_AT = "created_at";

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The template the statements run through. */
    private final JdbcTemplate jdbcTemplate;

    /** Mints identifiers and signing secrets for new subscriptions. */
    private final WebhookCredentialFactory credentials;

    /** The clock the registration instant is read from. */
    private final Clock clock;

    /** Maps a result row onto the neutral subscription record. */
    private final RowMapper<WebhookSubscription> mapper = JdbcWebhookSubscriptionStore::toSubscription;

    /**
     * Creates a store over the application's data source.
     *
     * @param jdbcTemplate the template the statements run through.
     * @param credentials  mints identifiers and secrets.
     * @param clock        the clock registration instants are read from.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The template, credential factory and clock are shared singleton collaborators supplied by "
            + "the container.")
    public JdbcWebhookSubscriptionStore(
        final JdbcTemplate jdbcTemplate, final WebhookCredentialFactory credentials, final Clock clock) {

        this.jdbcTemplate = jdbcTemplate;
        this.credentials = credentials;
        this.clock = clock;
    }

    @Override
    @Transactional
    public WebhookRegistration register(
        final URI endpoint, final List<String> eventTypes, final @Nullable String tenant,
        final @Nullable String description) {

        final String id = credentials.newSubscriptionId();
        final String secret = credentials.newSecret();
        final WebhookSubscription subscription
            = new WebhookSubscription(id, endpoint, eventTypes, tenant, true, description, clock.instant());
        jdbcTemplate.update(INSERT_SQL, id, endpoint.toString(), String.join(TYPE_SEPARATOR, eventTypes),
            tenantOf(tenant), secret, true, description,
            LocalDateTime.ofInstant(subscription.createdAt(), ZoneOffset.UTC));
        return new WebhookRegistration(subscription, secret);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebhookSubscription> findAll(final @Nullable String tenant) {

        return jdbcTemplate.query(SELECT_ALL_SQL, mapper, tenantOf(tenant));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebhookSubscription> find(final String id, final @Nullable String tenant) {

        return jdbcTemplate.query(SELECT_ONE_SQL, mapper, id, tenantOf(tenant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebhookSubscription> findMatching(final String eventType, final @Nullable String tenant) {

        // Matching is applied in memory rather than in SQL because the wanted types are stored as one column: a
        // LIKE would match "Order.CREATED" inside "Order.CREATED_DRAFT" and deliver events nobody subscribed to.
        return jdbcTemplate.query(SELECT_ACTIVE_SQL, mapper, tenantOf(tenant))
            .stream()
            .filter(subscription -> subscription.accepts(eventType))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> secretOf(final String id) {

        return jdbcTemplate.query(SELECT_SECRET_SQL, (rs, row) -> rs.getString(1), id).stream().findFirst();
    }

    @Override
    @Transactional
    public Optional<String> rotateSecret(final String id, final @Nullable String tenant) {

        final String secret = credentials.newSecret();
        final int updated = jdbcTemplate.update(UPDATE_SECRET_SQL, secret, id, tenantOf(tenant));

        if (updated == 0) {

            return Optional.empty();
        }
        return Optional.of(secret);
    }

    @Override
    @Transactional
    public boolean delete(final String id, final @Nullable String tenant) {

        return jdbcTemplate.update(DELETE_SQL, id, tenantOf(tenant)) > 0;
    }

    private static String tenantOf(final @Nullable String tenant) {

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }

    // rowNum is unused: RowMapper's contract passes it, but a subscription is fully described by its own row.
    @SuppressWarnings("PMD.UnusedFormalParameter")
    private static WebhookSubscription toSubscription(final ResultSet rs, final int rowNum) throws SQLException {

        final String storedTenant = rs.getString("tenant");
        return new WebhookSubscription(rs.getString("id"), URI.create(rs.getString("endpoint")),
            splitTypes(rs.getString("event_types")), tenantOrNull(storedTenant), rs.getBoolean("active"),
            rs.getString("description"), createdAtOf(rs));
    }

    private static Instant createdAtOf(final ResultSet rs) throws SQLException {

        return Objects.requireNonNull(rs.getObject(CREATED_AT, LocalDateTime.class), CREATED_AT)
            .toInstant(ZoneOffset.UTC);
    }

    private static @Nullable String tenantOrNull(final String storedTenant) {

        if (NO_TENANT.equals(storedTenant)) {

            return null;
        }
        return storedTenant;
    }

    private static List<String> splitTypes(final @Nullable String stored) {

        if (stored == null || stored.isBlank()) {

            return List.of();
        }
        return List.of(stored.split(TYPE_SEPARATOR));
    }
}
