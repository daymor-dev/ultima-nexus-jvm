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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the framework's opt-in
 * {@code SecurityFilterChainAutoConfig} backs off cleanly when the
 * application supplies its own {@link SecurityFilterChain} bean.
 *
 * <p>
 * Activates the framework's filter-chain module via
 * {@code ultima-nexus.security.filter-chain.enabled=true} so the
 * autoconfig would normally register its own chain — and supplies a
 * user-defined chain that permits every request. The framework's
 * {@code @ConditionalOnMissingBean(SecurityFilterChain.class)} guard
 * causes it to step aside, leaving the user's chain as the sole
 * registered chain.
 * </p>
 *
 * <p>
 * Exactly one {@link SecurityFilterChain} bean is present in the
 * application context (the user-defined one — the framework's
 * default did NOT register). This pins the {@code "applications
 * can supply their own chain"} contract documented in
 * {@code security.adoc} against a real end-to-end stack.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecurityFilterChainBackOffFT.PermitAllChainConfig.class
})
@ActiveProfiles("secured")
class SecurityFilterChainBackOffFT {

    /** Application context — queried to count registered filter chains. */
    @Autowired
    private ApplicationContext context;

    @Test
    void shouldRegisterExactlyOneSecurityFilterChainAndItIsTheUserSupplied() {

        final String[] chainNames = context.getBeanNamesForType(SecurityFilterChain.class);

        assertThat(chainNames).as("Exactly one SecurityFilterChain bean should be registered — the user's").hasSize(1);
        assertThat(chainNames[0])
            .as("The registered chain should be the user-supplied bean, not the framework's default")
            .isEqualTo("userPermitAllSecurityFilterChain");
    }

    /**
     * Test configuration registering a permissive
     * {@link SecurityFilterChain} that satisfies the framework's
     * {@code @ConditionalOnMissingBean} guard and proves the
     * back-off contract end-to-end.
     */
    @TestConfiguration
    static class PermitAllChainConfig {

        /**
         * Registers a user-defined chain that permits every
         * request — proves the framework's
         * {@code SecurityFilterChainAutoConfig} backs off when a
         * user bean is present.
         *
         * @param  http      The Spring Security DSL builder.
         * @return           The configured chain.
         * @throws Exception Propagated from Spring Security DSL
         *                   {@code build()}; the unavoidable vendor
         *                   API boundary.
         */
        @Bean
        @SuppressWarnings({
            "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
        })
        @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
        SecurityFilterChain userPermitAllSecurityFilterChain(final HttpSecurity http) throws Exception {

            http.csrf(AbstractHttpConfigurer::disable);
            http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
            http.authorizeHttpRequests(reg -> reg.anyRequest().permitAll());
            return http.build();
        }
    }
}
