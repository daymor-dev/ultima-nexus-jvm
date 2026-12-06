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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy.r2dbc;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.AuthorizingReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SelfOrRoleSubjectAccessPolicy;

/**
 * Wires who may reach the reactive subject-data port.
 *
 * <p>
 * Kept apart from the store wiring because it is the access rule, not the storage: the policy and the authorizing
 * port that every in-process caller of the reactive port passes through, whichever transport it serves.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AuthorizingReactiveSubjectDataPort
 * @since  0.9.0
 */
@AutoConfiguration(after = R2dbcPrivacyAutoConfig.class)
@ConditionalOnBean(name = PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT)
public class R2dbcPrivacyAccessAutoConfig {

    /**
     * Publishes the rule deciding who may export or erase a data subject: the subject themself or a caller holding a
     * role the subject entity admits, nobody else.
     *
     * <p>
     * The generated reactive privacy controller injects this and asks it before every request, so an application that
     * declares no policy of its own is refused rather than open. Declaring a {@link SubjectAccessPolicy} bean replaces
     * it.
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
     * Publishes the reactive subject-data port every caller injects, which asks the access policy before it reads or
     * erases.
     *
     * <p>
     * Primary so a frontend privacy page, a resolver, a gRPC service or a job that injects a
     * {@code ReactiveSubjectDataPort} is judged by the same policy and the same per-entity roles as the generated
     * controller.
     * </p>
     *
     * @param  rawPort the reactive orchestrator.
     * @param  policy  the rule deciding who may act on a subject.
     * @param  scopes  the roles each subject entity admits, declared by the generated controllers.
     * @return         the authorizing port.
     */
    @Bean
    @Primary
    @ConditionalOnMissingBean(AuthorizingReactiveSubjectDataPort.class)
    public AuthorizingReactiveSubjectDataPort ultimaNexusAuthorizingReactiveSubjectDataPort(
        @Qualifier(PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT) final ReactiveSubjectDataPort rawPort,
        final SubjectAccessPolicy policy, final ObjectProvider<SubjectAccessScope> scopes) {

        return new AuthorizingReactiveSubjectDataPort(rawPort, policy,
            type -> SubjectAccessScope.rolesFor(scopes.orderedStream(), type));
    }
}
