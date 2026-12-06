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

package dev.daymor.ultimanexus.jvm.configuration.spring.history;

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

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityContribution;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityRegistry;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.DisclosingHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.EntityEventHistoryBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;

/**
 * Spring Boot auto-configuration wiring the backend-neutral half of the
 * audit-history surface.
 *
 * <p>
 * Collects every {@link AuditedEntityContribution} the generated stack
 * contributed into one {@link AuditedEntityRegistry}, and registers the
 * {@link EntityEventHistoryBridge} that appends one revision per
 * committed change to an audited entity. An application that audits
 * nothing gets an empty registry and a bridge that returns immediately on
 * every event, so the capability costs a map lookup per write until an
 * entity opts in.
 * </p>
 *
 * <p>
 * The read port is wrapped in a {@link DisclosingHistoryPort} whenever
 * the application enforces field-level restrictions, so a field withheld
 * from a caller on the entity is withheld in its trail too and the audit
 * surface cannot be used to read around the restriction.
 * </p>
 *
 * <p>
 * The storing half — the port implementations themselves — comes from
 * whichever persistence backend the application uses, so this
 * configuration works unchanged over a JPA, jOOQ, or R2DBC store.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AuditedEntityRegistry
 * @see    EntityEventHistoryBridge
 * @since  0.9.0
 */
// Ordered by name after the backend store configurations (this module knows none of them) so the
// bean conditions on the store-dependent beans below see whether a store registered. Without a store
// — a client-bound frontend deployable, an application with no database — recording backs off
// instead of failing on an injection the classpath cannot satisfy. After the mapper and the validator for the
// same reason: restoring a revision reads through the mapper and validates when the application validates.
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.history.jpa.JpaHistoryAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.history.r2dbc.R2dbcHistoryStoreAutoConfig",
    "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
    "org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration"
})
public class HistoryAutoConfig {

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
     * Registers the bridge appending one revision per committed change
     * to an audited entity.
     *
     * @param  registry          which entities keep a trail.
     * @param  writer            the append-only recording seam.
     * @param  history           the read seam consulted for the previous
     *                           state under the diff strategy.
     * @param  securityAccessors the optional caller accessor.
     * @param  tenantContexts    the optional current-tenant seam.
     * @return                   the recording bridge.
     */
    @Bean
    @ConditionalOnBean(HistoryWriterPort.class)
    @ConditionalOnMissingBean(EntityEventHistoryBridge.class)
    public EntityEventHistoryBridge ultimaNexusHistoryBridge(
        final AuditedEntityRegistry registry, final HistoryWriterPort writer,
        @Qualifier(HistoryPortBeans.RAW_READ_PORT) final HistoryPort history,
        final ObjectProvider<SecurityContextAccessor> securityAccessors,
        final ObjectProvider<TenantContext> tenantContexts) {

        return new EntityEventHistoryBridge(registry, writer, history, securityAccessors, tenantContexts,
            Clock.systemUTC());
    }

    /**
     * Wraps the read port so every revision is disclosed according to
     * the caller's field restrictions.
     *
     * @param  history       the store the revisions are read from.
     * @param  decisions     the shared disclosure rule, absent when the
     *                       application enforces no field restriction.
     * @param  contributions the contributions naming each audited
     *                       entity's restricted-field-carrying type.
     * @return               the disclosing read port.
     */
    @Bean
    @Primary
    @ConditionalOnBean(name = HistoryPortBeans.RAW_READ_PORT)
    @ConditionalOnMissingBean(name = "ultimaNexusDisclosingHistoryPort")
    public HistoryPort ultimaNexusDisclosingHistoryPort(
        @Qualifier(HistoryPortBeans.RAW_READ_PORT) final HistoryPort history,
        final ObjectProvider<FieldDisclosureDecisions> decisions,
        final ObjectProvider<AuditedEntityContribution> contributions) {

        final FieldDisclosureDecisions rule = decisions.getIfAvailable();
        final Map<String, Class<?>> restrictedTypes = restrictedTypesOf(contributions);

        if (rule == null || restrictedTypes.isEmpty()) {

            return history;
        }
        return new DisclosingHistoryPort(history, rule, restrictedTypes);
    }

    /**
     * Registers the builder of the replace request that restores an earlier revision.
     *
     * <p>
     * It reads the request through the application's own mapper and checks it with the application's own
     * validator, so a restore converts and validates values exactly as a replace sent over the wire does.
     * </p>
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
