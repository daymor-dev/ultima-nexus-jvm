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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;

/**
 * Converts between a delivery and the {@code webhook_delivery} row the
 * reactive store reads and writes.
 *
 * <p>
 * Held apart from the store so the store is only its transitions: binding an
 * attempt's state and reading a row back are the same for every statement.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    R2dbcWebhookDeliveryStore
 * @since  0.9.0
 */
final class R2dbcWebhookDeliveryRows {

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The column name of the tenant. */
    private static final String TENANT = "tenant";

    /** The bind name of the schedule. */
    private static final String NEXT_ATTEMPT_AT = "nextAttemptAt";

    /** The bind name of the last received status. */
    private static final String LAST_STATUS_CODE = "lastStatusCode";

    /** The bind name of the last failure detail. */
    private static final String LAST_ERROR = "lastError";

    /** The bind and column name of the delivery status. */
    private static final String STATUS = "status";

    /** The bind and column name of the attempt count. */
    private static final String ATTEMPTS = "attempts";

    private R2dbcWebhookDeliveryRows() {

        // Not instantiable
    }

    /**
     * Returns the value the tenant column stores for the given tenant.
     *
     * @param  tenant the tenant, or {@code null} in a single-tenant
     *                deployment.
     * @return        the stored value.
     */
    static String tenantOf(final @Nullable String tenant) {

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }

    /**
     * Returns the instant as the zone-less UTC timestamp the table stores.
     *
     * @param  instant the instant.
     * @return         the stored value.
     */
    static LocalDateTime utcOf(final Instant instant) {

        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /**
     * Binds an attempt's state onto a statement.
     *
     * <p>
     * R2DBC rejects a plain null bind, so an absent schedule, status or
     * detail is bound as a typed null instead.
     * </p>
     *
     * @param  spec    the statement.
     * @param  attempt the attempt state.
     * @return         the statement with the attempt bound.
     */
    static DatabaseClient.GenericExecuteSpec bindAttempt(
        final DatabaseClient.GenericExecuteSpec spec, final WebhookAttempt attempt) {

        final DatabaseClient.GenericExecuteSpec bound
            = spec.bind(STATUS, attempt.status().name()).bind(ATTEMPTS, attempt.count());
        return bindError(bindStatusCode(bindSchedule(bound, attempt.nextAttemptAt()), attempt.statusCode()),
            attempt.error());
    }

    /**
     * Reads a delivery back from its row.
     *
     * @param  row the row, keyed by column name.
     * @return     the delivery.
     */
    static WebhookDelivery toDelivery(final Map<String, Object> row) {

        final String storedTenant = String.valueOf(row.get(TENANT));
        final String tenant;

        if (NO_TENANT.equals(storedTenant)) {

            tenant = null;
        } else {

            tenant = storedTenant;
        }
        final WebhookEvent event
            = new WebhookEvent(String.valueOf(row.get("event_id")), String.valueOf(row.get("event_type")),
                EntityRef.of(String.valueOf(row.get("entity_type")), String.valueOf(row.get("entity_id"))),
                String.valueOf(row.get("payload")), tenant, instantOf(row.get("occurred_at")));
        final WebhookAttempt attempt
            = new WebhookAttempt(WebhookDeliveryStatus.valueOf(String.valueOf(row.get(STATUS))),
                ((Number) row.get(ATTEMPTS)).intValue(), nullableInstantOf(row.get("next_attempt_at")),
                statusCodeOf(row.get("last_status_code")), textOf(row.get("last_error")));
        return new WebhookDelivery(String.valueOf(row.get("id")), String.valueOf(row.get("subscription_id")), event,
            attempt, instantOf(row.get("updated_at")));
    }

    private static DatabaseClient.GenericExecuteSpec bindSchedule(
        final DatabaseClient.GenericExecuteSpec spec, final @Nullable Instant nextAttemptAt) {

        if (nextAttemptAt == null) {

            return spec.bindNull(NEXT_ATTEMPT_AT, LocalDateTime.class);
        }
        return spec.bind(NEXT_ATTEMPT_AT, utcOf(nextAttemptAt));
    }

    private static DatabaseClient.GenericExecuteSpec bindStatusCode(
        final DatabaseClient.GenericExecuteSpec spec, final @Nullable Integer statusCode) {

        if (statusCode == null) {

            return spec.bindNull(LAST_STATUS_CODE, Integer.class);
        }
        return spec.bind(LAST_STATUS_CODE, statusCode);
    }

    private static DatabaseClient.GenericExecuteSpec bindError(
        final DatabaseClient.GenericExecuteSpec spec, final @Nullable String error) {

        if (error == null) {

            return spec.bindNull(LAST_ERROR, String.class);
        }
        return spec.bind(LAST_ERROR, error);
    }

    private static Instant instantOf(final Object value) {

        return ((LocalDateTime) value).toInstant(ZoneOffset.UTC);
    }

    private static @Nullable Instant nullableInstantOf(final @Nullable Object value) {

        if (value == null) {

            return null;
        }
        return instantOf(value);
    }

    private static @Nullable Integer statusCodeOf(final @Nullable Object value) {

        if (value == null) {

            return null;
        }
        return ((Number) value).intValue();
    }

    private static @Nullable String textOf(final @Nullable Object value) {

        if (value == null) {

            return null;
        }
        return String.valueOf(value);
    }
}
