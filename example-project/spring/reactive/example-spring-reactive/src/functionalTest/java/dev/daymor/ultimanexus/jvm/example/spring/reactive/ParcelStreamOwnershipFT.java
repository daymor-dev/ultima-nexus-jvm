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
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves {@code @OwnedBy} holds over the live change feed on the reactive stack, end to end over HTTP.
 *
 * <p>
 * Two couriers hold the same role and both listen to {@code /api/parcels/stream}. Each creates parcels; each must
 * receive the events of their own parcels and never the other's. The caller's scope is resolved from the Reactor
 * context
 * inside the stream, so this fails if the principal does not reach the filter. Each courier receiving their own parcel
 * guards against a feed that delivers nothing passing the negative case.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class ParcelStreamOwnershipFT {

    /** The weight every created parcel carries. */
    private static final int WEIGHT = 3;

    /** The parcel collection. */
    private static final String PARCELS = "/api/parcels";

    /** The parcel change feed. */
    private static final String FEED = PARCELS + "/stream";

    /** The role both couriers hold, so only ownership can separate them. */
    private static final String COURIER = "COURIER";

    /** The first courier. */
    private static final String ALICE = "stream-alice";

    /** The second courier, whose parcels must never reach the first. */
    private static final String BOB = "stream-bob";

    /** The header the resource server reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** How long a feed may take to deliver an event. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** How often the writes repeat while the listeners subscribe. */
    private static final Duration POLL = Duration.ofMillis(500);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the couriers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldDeliverEachCourierOnlyTheirOwnParcels() {

        final List<String> aliceFeed = new CopyOnWriteArrayList<>();
        final List<String> bobFeed = new CopyOnWriteArrayList<>();
        final Disposable alice = listen(ALICE, aliceFeed);
        final Disposable bob = listen(BOB, bobFeed);
        final List<String> aliceParcels = new CopyOnWriteArrayList<>();
        final List<String> bobParcels = new CopyOnWriteArrayList<>();

        try {

            // The listeners subscribe asynchronously and a change committed before is not replayed, so keep writing
            // until each has received a parcel of its own.
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                aliceParcels.add(create(ALICE));
                bobParcels.add(create(BOB));
                assertThat(String.join("\n", aliceFeed)).contains(aliceParcels.getLast());
                assertThat(String.join("\n", bobFeed)).contains(bobParcels.getLast());
            });

            // Both listeners are subscribed now: one more parcel each, awaited at its owner.
            final String aliceLast = create(ALICE);
            final String bobLast = create(BOB);
            aliceParcels.add(aliceLast);
            bobParcels.add(bobLast);
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                assertThat(String.join("\n", aliceFeed)).contains(aliceLast);
                assertThat(String.join("\n", bobFeed)).contains(bobLast);
            });

            final String aliceSeen = String.join("\n", aliceFeed);
            final String bobSeen = String.join("\n", bobFeed);

            assertThat(bobParcels).noneMatch(aliceSeen::contains);
            assertThat(aliceParcels).noneMatch(bobSeen::contains);
        } finally {

            alice.dispose();
            bob.dispose();
        }
    }

    private Disposable listen(final String subject, final List<String> received) {

        return WebClient.create("http://localhost:" + port)
            .get()
            .uri(FEED)
            .accept(MediaType.TEXT_EVENT_STREAM)
            .header(AUTHORIZATION, "Bearer " + tokens.mintForSubject(subject, COURIER))
            .retrieve()
            .bodyToFlux(String.class)
            .subscribe(received::add, failure -> received.add("FAILED " + failure));
    }

    private String create(final String subject) {

        return CourierFixtures.idOf(couriers.clientFor(subject)
            .post()
            .uri(PARCELS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("label", CourierFixtures.unique("Parcel"), "depot", "North", "weight", WEIGHT, "courier",
                subject))
            .exchange());
    }
}
