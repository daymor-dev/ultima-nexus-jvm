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

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

/**
 * Drives the annotations' endpoints as couriers and dispatchers, for the suites
 * that prove row ownership on the reactive stack.
 *
 * <p>
 * Every suite needs the same two callers and the same way to create an
 * annotation as one of them, so the plumbing lives here and each suite keeps only
 * the assertions that make it a different proof. It is imported by those suites
 * and deliberately not component-scanned, so other suites' contexts never see it.
 * </p>
 *
 * {@snippet :
 *
 * @Import(CourierFixtures.class)
 * class SomeFT {
 *
 *     @Autowired
 *     private CourierFixtures couriers;
 * }
 *
 * String annotation = couriers.createAnnotationAs("courier-alice", false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CourierFixtures {

    /** The annotations' collection endpoint. */
    private static final String ANNOTATIONS = "/api/annotations";

    /** The role every courier holds, so only ownership can separate them. */
    private static final String COURIER = "COURIER";

    /** The role permitted to write the shared annotations. */
    private static final String DISPATCHER = "DISPATCHER";

    /** The JSON field holding an annotation's note. */
    private static final String NOTE = "note";

    /** The property holding the port the application bound to. */
    private static final String PORT_PROPERTY = "local.server.port";

    /** The bearer-token header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The loopback base URL every client binds to. */
    private static final String LOCALHOST = "http://localhost:";

    /** How many characters of a random UUID make a text unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** Answers the port the application bound to, which is known only once the server has started. */
    private final Environment environment;

    /** Mints the tokens each caller authenticates with. */
    private final JwtTestFactory jwtTestFactory;

    /**
     * Creates the fixtures for a running application.
     *
     * @param springEnvironment the environment answering the port the application bound to.
     * @param factory           the factory minting each caller's token.
     */
    CourierFixtures(final Environment springEnvironment, final JwtTestFactory factory) {

        this.environment = springEnvironment;
        this.jwtTestFactory = factory;
    }

    /**
     * Returns a client calling as a courier.
     *
     * @param  subject the courier's subject.
     * @return         the client.
     */
    WebTestClient clientFor(final String subject) {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + environment.getProperty(PORT_PROPERTY))
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, COURIER))
            .build();
    }

    /**
     * Returns a client calling as the subject with exactly the given roles.
     *
     * @param  subject the caller's subject.
     * @param  roles   the roles the token carries.
     * @return         the client.
     */
    WebTestClient clientWithRoles(final String subject, final String... roles) {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + environment.getProperty(PORT_PROPERTY))
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }

    /**
     * Returns a client calling as the dispatcher, who may write shared rows.
     *
     * @return the client.
     */
    WebTestClient dispatcherClient() {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + environment.getProperty(PORT_PROPERTY))
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject("dispatch-desk", COURIER, DISPATCHER))
            .build();
    }

    /**
     * Creates an annotation the courier owns.
     *
     * @param  subject   the courier's subject.
     * @param  published whether the courier shows it to the other couriers.
     * @return           the annotation's identifier.
     */
    String createAnnotationAs(final String subject, final boolean published) {

        return idOf(clientFor(subject).post()
            .uri(ANNOTATIONS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, unique("Annotation"), "owner", subject, "published", published))
            .exchange());
    }

    /**
     * Creates a shared annotation, as the dispatcher.
     *
     * @return the annotation's identifier.
     */
    String createSharedAnnotation() {

        return idOf(dispatcherClient().post()
            .uri(ANNOTATIONS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, unique("Shared annotation")))
            .exchange());
    }

    /**
     * Reads the identifier a create answered.
     *
     * @param  created the create's response.
     * @return         the identifier.
     */
    static String idOf(final WebTestClient.ResponseSpec created) {

        final AtomicReference<String> id = new AtomicReference<>("");

        created.expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath("$.id")
            .value(found -> id.set(String.valueOf(found)));
        return id.get();
    }

    /**
     * Returns a response body as text.
     *
     * @param  body the body, possibly absent.
     * @return      the text, empty for an absent body.
     */
    static String textOf(final byte @Nullable [] body) {

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    /**
     * Makes a text unique to one test run.
     *
     * @param  stem the readable part.
     * @return      the stem with a random suffix.
     */
    static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}
