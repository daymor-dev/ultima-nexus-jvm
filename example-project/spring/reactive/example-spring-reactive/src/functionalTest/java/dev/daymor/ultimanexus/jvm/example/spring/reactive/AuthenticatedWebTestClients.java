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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.time.Duration;

import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

/**
 * Builds the {@link WebTestClient} every hand-written functional test in this
 * example drives the application through.
 *
 * <p>
 * {@code Consignment} is {@code @Secured}, and the framework's filter chain is
 * application-wide: one secured entity makes every endpoint require a
 * credential, including those of entities that declare no roles. A suite
 * exercising some other capability therefore still has to authenticate,
 * though it asserts nothing about security — so the token is attached once,
 * here, rather than in each suite.
 * </p>
 *
 * {@snippet :
 *
 * client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AuthenticatedWebTestClients {

    /** Roles the token carries: the union of every role this example gates on. */
    private static final String[] ROLES = {
        "USER", "ADMIN"
    };

    /** The header the reactive resource server reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** The origin prefix of the running server. */
    private static final String LOCALHOST = "http://localhost:";

    /** The scheme prefixing the token value. */
    private static final String BEARER = "Bearer ";

    /**
     * The most bytes a client buffers of one response. The OpenAPI document of this example describes every entity of
     * the application and outgrows the 256 KiB default of the codec; 4 MiB leaves room for the document to grow.
     */
    private static final int MAX_BODY_BYTES = 4 * 1024 * 1024;

    /** How long a client waits for a response; the first OpenAPI request builds the document lazily. */
    private static final Duration RESPONSE_TIMEOUT = Duration.ofMinutes(1);

    private AuthenticatedWebTestClients() {

        // Not instantiable
    }

    /**
     * Returns a client bound to the running server whose every request carries
     * a signed token.
     *
     * @param  port    the randomly assigned server port.
     * @param  factory the factory minting the signed token.
     * @return         the authenticated client.
     */
    static WebTestClient boundTo(final int port, final JwtTestFactory factory) {

        return boundTo(port, factory, ROLES);
    }

    /**
     * Returns a client whose token carries exactly the roles given.
     *
     * <p>
     * A per-field restriction is proven by comparing what two differently
     * privileged callers receive, and each caller's roles travel in their own
     * signed token — so a suite asserting field access needs a client per role
     * set rather than the one union-of-everything client the other suites share.
     * </p>
     *
     * @param  port    the randomly assigned server port.
     * @param  factory the factory minting the signed token.
     * @param  roles   the roles the token carries.
     * @return         the authenticated client.
     */
    static WebTestClient boundTo(final int port, final JwtTestFactory factory, final String... roles) {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_BODY_BYTES))
            .responseTimeout(RESPONSE_TIMEOUT)
            .defaultHeader(AUTHORIZATION, BEARER + factory.mintForRoles(roles))
            .build();
    }

    /**
     * Returns a client whose token names the given subject, so the author a write records is the one the case chose.
     *
     * <p>
     * The audit columns of an auditable entity record the signed-in principal, which is the token's subject; a suite
     * proving who wrote a row therefore needs a caller of its own rather than the shared test subject.
     * </p>
     *
     * @param  port    the randomly assigned server port.
     * @param  factory the factory minting the signed token.
     * @param  subject the subject the token names.
     * @return         the authenticated client.
     */
    static WebTestClient boundToSubject(final int port, final JwtTestFactory factory, final String subject) {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_BODY_BYTES))
            .responseTimeout(RESPONSE_TIMEOUT)
            .defaultHeader(AUTHORIZATION, BEARER + factory.mintForSubject(subject, ROLES))
            .build();
    }
}
