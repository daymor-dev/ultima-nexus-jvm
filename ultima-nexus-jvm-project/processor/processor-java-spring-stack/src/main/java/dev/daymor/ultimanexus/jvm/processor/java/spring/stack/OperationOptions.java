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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.ScheduledAction;

/**
 * Bundles the extra ways a generated stack can be reached beyond its own
 * CRUD surface — the {@code @Export} downloads, the {@code @Schedule}
 * clock-driven invocations, and the {@code @History} audit trail.
 *
 * <p>
 * All are opt-in companion annotations read from the same entity element
 * and all add an entry point to the stack rather than changing how it
 * persists or maps, so they travel as one value rather than parallel
 * components. Each defaults to its absent form when its annotation is not
 * present.
 * </p>
 *
 * {@snippet :
 *
 * OperationOptions operations = OperationOptions.none();
 * }
 *
 * @param  exportConfig    the resolved {@code @Export} configuration; drives
 *                         the generated {@code GET /export.<format>}
 *                         endpoints.
 * @param  schedules       the {@code @Schedule} declarations in source order;
 *                         drive the generated schedule registrar.
 * @param  historyConfig   the resolved {@code @History} configuration; drives
 *                         the generated audited-entity contribution and the
 *                         {@code GET /{id}/history} endpoints.
 * @param  privacyConfig   the resolved {@code @PersonalData} configuration;
 *                         drives the typed client's subject access and
 *                         erasure methods.
 * @param  webhookConfig   the resolved {@code @WebhookSubscribable}
 *                         configuration; drives the generated subscription
 *                         registry and the client methods managing it.
 * @param  expiryConfig    the resolved {@code @Expires} declaration, or
 *                         {@code null} when the entity declares none; drives
 *                         the generated expiry-purge registrar.
 * @param  childlessConfig the resolved {@code @PurgeChildless} declaration,
 *                         or {@code null} when the entity declares none; drives
 *                         the generated childless-purge registrar.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record OperationOptions(
    ExportConfig exportConfig, List<ScheduledAction> schedules, HistoryConfig historyConfig,
    PersonalDataConfig privacyConfig, WebhookSubscribableConfig webhookConfig, @Nullable ExpiryConfig expiryConfig,
    @Nullable ChildlessConfig childlessConfig) {

    /** The shared empty options returned by {@link #none()}. */
    private static final OperationOptions NONE = new OperationOptions(ExportConfig.disabled(), List.of(),
        HistoryConfig.disabled(), PersonalDataConfig.disabled(), WebhookSubscribableConfig.disabled(), null, null);

    /**
     * Canonical constructor performing null-validation and defensively
     * copying the declaration list.
     *
     * @param exportConfig    the resolved export configuration.
     * @param schedules       the schedule declarations in source order.
     * @param historyConfig   the resolved audit-history configuration.
     * @param privacyConfig   the resolved personal-data configuration.
     * @param webhookConfig   the resolved managed-webhook configuration.
     * @param expiryConfig    the resolved expiry-purge declaration, or {@code null}.
     * @param childlessConfig the resolved childless-purge declaration, or {@code null}.
     */
    public OperationOptions {

        Objects.requireNonNull(exportConfig, "exportConfig");
        Objects.requireNonNull(schedules, "schedules");
        Objects.requireNonNull(historyConfig, "historyConfig");
        Objects.requireNonNull(privacyConfig, "privacyConfig");
        Objects.requireNonNull(webhookConfig, "webhookConfig");
        schedules = List.copyOf(schedules);
    }

    /**
     * Returns the options for an entity carrying neither companion
     * annotation.
     *
     * @return the shared empty {@code OperationOptions}.
     */
    public static OperationOptions none() {

        return NONE;
    }

    /**
     * Returns whether any schedule is declared on the entity.
     *
     * @return {@code true} when at least one declaration is present.
     */
    public boolean hasSchedules() {

        return !schedules.isEmpty();
    }
}
