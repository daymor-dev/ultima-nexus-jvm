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

package dev.daymor.ultimanexus.jvm.configuration.spring.history.r2dbc;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.Validator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history.ReactiveDisclosingHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history.ReactiveEntityEventHistoryBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityContribution;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityRegistry;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryDisclosure;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRecordFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;

/**
 * Spring Boot auto-configuration wiring the backend-neutral half of the
 * reactive audit-history surface — the audited-entity registry, the reactive
 * recording bridge, and the disclosing reactive read port.
 *
 * <p>
 * The reactive peer of {@code HistoryAutoConfig}, split from the
 * {@link R2dbcHistoryStoreAutoConfig store half} the way the blocking neutral
 * configuration is split from {@code JpaHistoryAutoConfig}: the store is
 * backend-specific, this recording bridge and disclosing wrapper are
 * backend-neutral. The bridge appends one revision per committed reactive
 * write — returning the append as a publisher Spring subscribes at commit, so
 * it never blocks the event loop — and the disclosing port applies the
 * caller's field restrictions to every revision read back. A reactive
 * application does not pull the blocking history configuration onto its
 * classpath, so the reactive registry and bridge live here rather than being
 * shared with it, and so does the request builder the reactive restore route
 * replaces an entity with.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveEntityEventHistoryBridge
 * @since  0.9.0
 */
// After the mapper and the validator by name: restoring a revision reads through the mapper and validates when the
// application validates, and the bean conditions below must see whether either registered.
@AutoConfiguration(after = R2dbcHistoryStoreAutoConfig.class, afterName = {
    "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
    "org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration"
})
public class R2dbcHistoryAutoConfig {

    /**
     * Merges every contributed audited entity into one registry.
     *
     * @param  contributions the contributions the generated stack
     *                       registered.
     * @return               the merged registry.
     */
    @Bean
    @ConditionalOnMissingBean(AuditedEntityRegistry.class)
    public AuditedEntityRegistry ultimaNexusAuditedEntityRegistry(
        final ObjectProvider<AuditedEntityContribution> contributions) {

        final Map<String, HistoryStrategy> merged = new LinkedHashMap<>();
        contributions.orderedStream().forEach(contribution -> merged.putAll(contribution.contribute()));
        return AuditedEntityRegistry.of(merged);
    }

    /**
     * Registers the reactive bridge appending one revision per committed
     * reactive change to an audited entity.
     *
     * @param  registry          which entities keep a trail.
     * @param  writer            the reactive append-only recording seam.
     * @param  history           the raw reactive read seam consulted for the
     *                           previous state under the diff strategy.
     * @param  securityAccessors the optional caller accessor.
     * @param  tenantContexts    the optional current-tenant seam.
     * @return                   the reactive recording bridge.
     */
    @Bean
    @ConditionalOnBean(ReactiveHistoryWriterPort.class)
    @ConditionalOnMissingBean(ReactiveEntityEventHistoryBridge.class)
    public ReactiveEntityEventHistoryBridge ultimaNexusReactiveHistoryBridge(
        final AuditedEntityRegistry registry, final ReactiveHistoryWriterPort writer,
        @Qualifier(HistoryPortBeans.RAW_REACTIVE_READ_PORT) final ReactiveHistoryPort history,
        final ObjectProvider<SecurityContextAccessor> securityAccessors,
        final ObjectProvider<TenantContext> tenantContexts) {

        return new ReactiveEntityEventHistoryBridge(registry, writer, history,
            new HistoryRecordFactory(securityAccessors, tenantContexts, Clock.systemUTC()));
    }

    /**
     * Wraps the reactive read port so every revision is disclosed according
     * to the caller's field restrictions.
     *
     * @param  history       the raw store the revisions are read from.
     * @param  decisions     the shared disclosure rule, absent when the
     *                       application enforces no field restriction.
     * @param  contributions the contributions naming each audited entity's
     *                       restricted-field-carrying type.
     * @return               the disclosing reactive read port.
     */
    @Bean
    @Primary
    @ConditionalOnBean(name = HistoryPortBeans.RAW_REACTIVE_READ_PORT)
    @ConditionalOnMissingBean(name = "ultimaNexusDisclosingReactiveHistoryPort")
    public ReactiveHistoryPort ultimaNexusDisclosingReactiveHistoryPort(
        @Qualifier(HistoryPortBeans.RAW_REACTIVE_READ_PORT) final ReactiveHistoryPort history,
        final ObjectProvider<FieldDisclosureDecisions> decisions,
        final ObjectProvider<AuditedEntityContribution> contributions) {

        final FieldDisclosureDecisions rule = decisions.getIfAvailable();
        final Map<String, Class<?>> restrictedTypes = restrictedTypesOf(contributions);

        if (rule == null || restrictedTypes.isEmpty()) {

            return history;
        }
        return new ReactiveDisclosingHistoryPort(history, new HistoryDisclosure(rule, restrictedTypes));
    }

    /**
     * Registers the builder of the replace request that restores an earlier revision over the reactive restore route.
     *
     * <p>
     * It reads the request through the application's own mapper and checks it with the application's own
     * validator, so a restore converts and validates values exactly as a replace sent over the wire does.
     * </p>
     *
     * {@snippet :
     *
     * Mono<OrderRequest> restored = Mono.fromSupplier(
     *     () -> restoreRequests.restoredRequest(currentOrder, revision, restorable, withheld, OrderRequest.class));
     * }
     *
     * @param  objectMapper the application's mapper.
     * @param  validators   the application's bean validator, when it validates beans.
     * @return              the restore request builder.
     */
    @Bean
    @ConditionalOnBean(ObjectMapper.class)
    @ConditionalOnMissingBean(HistoryRestoreRequests.class)
    public HistoryRestoreRequests ultimaNexusHistoryRestoreRequests(
        final ObjectMapper objectMapper, final ObjectProvider<Validator> validators) {

        return new HistoryRestoreRequests(objectMapper, validators.getIfAvailable());
    }

    private static
        Map<String, Class<?>> restrictedTypesOf(final ObjectProvider<AuditedEntityContribution> contributions) {

        final Map<String, Class<?>> restrictedTypes = new LinkedHashMap<>();
        final List<AuditedEntityContribution> ordered = contributions.orderedStream().toList();

        for (final AuditedEntityContribution contribution: ordered) {

            restrictedTypes.putAll(contribution.restrictedTypes());
        }
        return restrictedTypes;
    }
}
