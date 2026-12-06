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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security;

import org.springframework.boot.resttestclient.autoconfigure.RestTestClientBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Functional-test configuration that makes every request the injected
 * {@code RestTestClient} issues arrive authenticated.
 *
 * <p>
 * The framework's {@code SecurityFilterChain} is application-wide and ends
 * with {@code anyRequest().authenticated()}, so a single {@code @Secured}
 * entity anywhere in the application makes <em>every</em> endpoint require a
 * credential — including the endpoints of entities that declare no roles at
 * all. A suite that exercises some other capability therefore still has to
 * authenticate, even though it asserts nothing about security.
 * </p>
 *
 * <p>
 * Importing this configuration is the whole of that concern: it pulls in the
 * framework's turnkey {@link SecuredFtTestConfig} — the HMAC decoder the
 * chain's JWT resource server validates against, plus the factory that mints
 * matching tokens — then contributes a {@link RestTestClientBuilderCustomizer}
 * that stamps a signed bearer token onto the builder. Every request the
 * injected client makes is authenticated as a user holding the roles below,
 * and no test body changes.
 * </p>
 *
 * <p>
 * This authenticates <em>through</em> the framework's own chain rather than
 * replacing it, which is what the generated suites do too. A suite that
 * asserts the chain's behaviour — the unauthenticated and wrong-role outcomes
 * — imports {@link HeaderRoleSecurityTestConfig} under the
 * {@code secured-with-roles} profile instead, where the framework chain is
 * switched off and the test chain is the only one.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HeaderRoleSecurityTestConfig
 * @since  0.9.0
 */
@TestConfiguration
@Import(SecuredFtTestConfig.class)
public class AuthenticatedFtTestConfig {

    /**
     * Roles the default principal holds — the union of every role the
     * example's {@code @Secured} entities gate on, so a capability suite is
     * never refused for want of one.
     */
    private static final String[] DEFAULT_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** The header the chain's bearer-token filter reads. */
    private static final String AUTHORIZATION = "Authorization";

    /** The scheme prefixing the token value. */
    private static final String BEARER = "Bearer ";

    /**
     * Stamps a signed bearer token onto every request the injected
     * {@code RestTestClient} issues.
     *
     * @param  factory the factory minting the signed token.
     * @return         the builder customizer.
     */
    @Bean
    RestTestClientBuilderCustomizer authenticatedRestTestClientCustomizer(final JwtTestFactory factory) {

        return builder -> builder.defaultHeader(AUTHORIZATION, BEARER + factory.mintForRoles(DEFAULT_ROLES));
    }
}
