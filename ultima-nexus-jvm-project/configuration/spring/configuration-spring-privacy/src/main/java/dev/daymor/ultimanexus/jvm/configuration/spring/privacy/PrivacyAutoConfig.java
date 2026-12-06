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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.AuthorizingSubjectDataPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.DisclosingSubjectDataPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacySupportPorts;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SelfOrRoleSubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectDataContribution;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectErasureOrchestrator;

/**
 * Wires the data-privacy stack.
 *
 * <p>
 * Publishes the orchestrator that answers a subject's access and erasure
 * requests by driving every generated per-entity contribution in graph
 * order, and wraps it in the disclosing port so an export honours the
 * caller's field restrictions.
 * </p>
 *
 * <p>
 * Conditional on at least one contribution existing: an application with no
 * {@code @PersonalData} entity has no data subject to answer about, and
 * publishing the endpoints would advertise a capability with nothing behind
 * it.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SubjectErasureOrchestrator
 * @since  0.9.0
 */
// Ordered by name after the backend store configurations (this module knows none of them) so the optional key-store
// and trail-eraser lookups below resolve against a fully-populated context. Without the ordering a crypto-shred
// could find no key store and silently leave the subject's encrypted fields readable.
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.privacy.jpa.JpaPrivacyAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.privacy.r2dbc.R2dbcPrivacyAutoConfig"
})
@ConditionalOnBean(SubjectDataContribution.class)
public class PrivacyAutoConfig {

    /**
     * Groups the optional collaborators an erasure consults.
     *
     * @param  legalHolds      the application's legal-hold declarations.
     * @param  keyStore        the per-subject key store, when one exists.
     * @param  trailErasure    the audit-trail eraser, when one exists.
     * @param  securityContext the current-principal accessor.
     * @param  listeners       the application's pre-erase guards and post-erase hooks.
     * @return                 the grouped support ports.
     */
    @Bean
    @ConditionalOnMissingBean(PrivacySupportPorts.class)
    public PrivacySupportPorts ultimaNexusPrivacySupportPorts(
        final ObjectProvider<LegalHoldPort> legalHolds, final ObjectProvider<SubjectKeyStorePort> keyStore,
        final ObjectProvider<SubjectTrailErasurePort> trailErasure,
        final ObjectProvider<SecurityContextAccessor> securityContext,
        final ObjectProvider<SubjectErasureListener> listeners) {

        return new PrivacySupportPorts(legalHolds, keyStore, trailErasure, securityContext, listeners);
    }

    /**
     * Publishes the rule deciding who may export or erase a data subject: the subject themself or a caller holding a
     * role the subject entity admits, nobody else.
     *
     * <p>
     * The generated privacy controller injects this and asks it before every request, so an application that declares
     * no policy of its own is refused rather than open. Declaring a {@link SubjectAccessPolicy} bean replaces it.
     * </p>
     *
     * @param  securityContext the current-principal accessor.
     * @return                 the default access policy.
     */
    @Bean
    @ConditionalOnMissingBean(SubjectAccessPolicy.class)
    public SubjectAccessPolicy ultimaNexusSubjectAccessPolicy(
        final ObjectProvider<SecurityContextAccessor> securityContext) {

        return new SelfOrRoleSubjectAccessPolicy(securityContext);
    }

    /**
     * Publishes the undisclosed subject-data port.
     *
     * <p>
     * Registered under its own name so the disclosing wrapper below can
     * consume it without becoming a second candidate for the same
     * injection point.
     * </p>
     *
     * @param  contributions the generated per-entity contributions.
     * @param  support       the optional collaborators.
     * @return               the orchestrator.
     */
    @Bean(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT)
    @ConditionalOnMissingBean(name = PrivacyPortBeans.RAW_SUBJECT_DATA_PORT)
    public SubjectDataPort ultimaNexusRawSubjectDataPort(
        final List<SubjectDataContribution> contributions, final PrivacySupportPorts support) {

        return new SubjectErasureOrchestrator(contributions, support, Clock.systemUTC());
    }

    /**
     * Publishes the disclosing subject-data port, the layer that applies field restrictions to an export.
     *
     * <p>
     * Not primary: callers inject the authorizing port below, which wraps this one, so an ordinary
     * {@code SubjectDataPort} injection is refused for a stranger before any restricted field is even considered.
     * </p>
     *
     * @param  rawPort         the undisclosed orchestrator.
     * @param  decisions       the shared field-disclosure decisions.
     * @param  disclosureTypes the entity-type to restricted-type mapping.
     * @return                 the disclosing port.
     */
    @Bean
    @ConditionalOnBean(FieldDisclosureDecisions.class)
    @ConditionalOnMissingBean(DisclosingSubjectDataPort.class)
    public DisclosingSubjectDataPort ultimaNexusDisclosingSubjectDataPort(
        @Qualifier(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT) final SubjectDataPort rawPort,
        final FieldDisclosureDecisions decisions,
        final ObjectProvider<DisclosingSubjectDataPort.SubjectDisclosureTypes> disclosureTypes) {

        return new DisclosingSubjectDataPort(rawPort, decisions,
            disclosureTypes.getIfAvailable(() -> entityType -> null));
    }

    /**
     * Publishes the subject-data port every caller injects, which asks the access policy before it reads or erases.
     *
     * <p>
     * Primary so a frontend privacy page, a resolver, a gRPC service or a job that injects a {@code SubjectDataPort}
     * is judged by the same policy and the same per-entity roles as the generated controller. It wraps the
     * disclosing port when field restrictions exist and the raw one otherwise. A trusted system caller with no
     * signed-in user injects the raw port by its {@link PrivacyPortBeans#RAW_SUBJECT_DATA_PORT} name instead.
     * </p>
     *
     * @param  rawPort    the undisclosed orchestrator.
     * @param  disclosing the disclosing port, when field restrictions exist.
     * @param  policy     the rule deciding who may act on a subject.
     * @param  scopes     the roles each subject entity admits, declared by the generated controllers.
     * @return            the authorizing port.
     */
    @Bean
    @Primary
    @ConditionalOnMissingBean(AuthorizingSubjectDataPort.class)
    public AuthorizingSubjectDataPort ultimaNexusAuthorizingSubjectDataPort(
        @Qualifier(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT) final SubjectDataPort rawPort,
        final ObjectProvider<DisclosingSubjectDataPort> disclosing, final SubjectAccessPolicy policy,
        final ObjectProvider<SubjectAccessScope> scopes) {

        final SubjectDataPort delegate
            = Optional.<SubjectDataPort>ofNullable(disclosing.getIfAvailable()).orElse(rawPort);
        return new AuthorizingSubjectDataPort(delegate, policy,
            type -> SubjectAccessScope.rolesFor(scopes.orderedStream(), type));
    }
}
