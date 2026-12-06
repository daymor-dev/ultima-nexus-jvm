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

package dev.daymor.ultimanexus.jvm.configuration.spring.ownership.relational;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalOwnershipResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wiring tests for {@link RelationalOwnershipAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalOwnershipAutoConfigTest {

    /** The runner the assertions share. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(RelationalOwnershipAutoConfig.class));

    @Test
    void shouldPublishTheResolverWhenTheSecurityWiringSuppliedItsCollaborators() {

        runner.withUserConfiguration(SecurityBeans.class)
            .run(context -> assertThat(context).hasSingleBean(RelationalOwnershipResolver.class));
    }

    @Test
    void shouldNotPublishTheResolverWithoutTheSecurityWiring() {

        // A generated adapter asking for it then fails to start, which names the missing wiring
        // rather than silently serving unscoped rows.
        runner.run(context -> assertThat(context).doesNotHaveBean(RelationalOwnershipResolver.class));
    }

    @Test
    void shouldBackOffWhenTheApplicationDefinesItsOwnResolver() {

        runner.withUserConfiguration(SecurityBeans.class, OwnResolver.class)
            .run(context -> assertThat(context).hasSingleBean(RelationalOwnershipResolver.class)
                .getBean(RelationalOwnershipResolver.class)
                .isSameAs(context.getBean(OwnResolver.class).declared));
    }

    /** The collaborators the security auto-configuration publishes. */
    @Configuration(proxyBeanMethods = false)
    static class SecurityBeans {

        @Bean
        OwnershipRegistry registry() {

            return OwnershipRegistry.empty();
        }

        @Bean
        OwnershipResolver resolver() {

            return policy -> OwnershipScope.closed();
        }
    }

    /** An application-declared resolver the auto-configuration must not replace. */
    @Configuration(proxyBeanMethods = false)
    static class OwnResolver {

        /** The instance the assertion identifies. */
        private final RelationalOwnershipResolver declared
            = new RelationalOwnershipResolver(OwnershipRegistry.empty(), policy -> OwnershipScope.closed());

        @Bean
        RelationalOwnershipResolver mine() {

            return declared;
        }
    }
}
