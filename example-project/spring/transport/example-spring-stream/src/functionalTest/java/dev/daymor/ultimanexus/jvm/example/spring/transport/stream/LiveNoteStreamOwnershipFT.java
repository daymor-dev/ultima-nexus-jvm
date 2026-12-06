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

package dev.daymor.ultimanexus.jvm.example.spring.transport.stream;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test proving {@code @OwnedBy} holds over the live change feed on the servlet stack.
 *
 * <p>
 * Two callers hold the same role and both listen. Each creates notes; each must receive exactly their own notes' events
 * and never the other's. Asserting that each receives their own alongside the absence of the other's matters: a feed
 * that delivered nothing would pass every negative case on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class LiveNoteStreamOwnershipFT {

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The first caller. */
    private static final String ALICE = "stream-alice";

    /** The second caller, whose notes must never reach the first. */
    private static final String BOB = "stream-bob";

    /** The note collection. */
    private static final String NOTES = "/api/live-notes";

    /** The note change feed. */
    private static final String FEED = NOTES + "/stream";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The status of a created note. */
    private static final int CREATED = 201;

    /** The field the created note's identifier follows. */
    private static final String ID_FIELD = "\"id\":\"";

    /** How long a feed may take to deliver an event. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** How often the writes repeat while the listeners subscribe. */
    private static final Duration POLL = Duration.ofMillis(500);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    /** The HTTP client every request goes through. */
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void shouldDeliverEachCallerOnlyTheirOwnNotes() throws IOException, InterruptedException {

        final List<String> aliceFeed = new CopyOnWriteArrayList<>();
        final List<String> bobFeed = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> alice = listen(ALICE, aliceFeed);
        final CompletableFuture<Void> bob = listen(BOB, bobFeed);
        final List<String> aliceNotes = new CopyOnWriteArrayList<>();
        final List<String> bobNotes = new CopyOnWriteArrayList<>();

        try {

            // The listeners subscribe asynchronously and a change committed before is not replayed, so keep writing
            // until each has received a note of its own.
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                aliceNotes.add(create(ALICE));
                bobNotes.add(create(BOB));
                assertThat(String.join("\n", aliceFeed)).contains(aliceNotes.getLast());
                assertThat(String.join("\n", bobFeed)).contains(bobNotes.getLast());
            });

            // Both listeners are now subscribed: one more note each, and wait until it has arrived to its owner.
            final String aliceLast = create(ALICE);
            final String bobLast = create(BOB);
            aliceNotes.add(aliceLast);
            bobNotes.add(bobLast);
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                assertThat(String.join("\n", aliceFeed)).contains(aliceLast);
                assertThat(String.join("\n", bobFeed)).contains(bobLast);
            });

            final String aliceSeen = String.join("\n", aliceFeed);
            final String bobSeen = String.join("\n", bobFeed);

            assertThat(bobNotes).noneMatch(aliceSeen::contains);
            assertThat(aliceNotes).noneMatch(bobSeen::contains);
        } finally {

            alice.cancel(true);
            bob.cancel(true);
        }
    }

    private CompletableFuture<Void> listen(final String subject, final List<String> received) {

        return http.sendAsync(request(FEED, subject).build(), HttpResponse.BodyHandlers.ofLines())
            .thenAccept(response -> response.body().forEach(received::add));
    }

    private String create(final String subject) throws IOException, InterruptedException {

        final HttpRequest request = request(NOTES, subject).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"Call the carrier\"}"))
            .build();
        final HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(CREATED);

        final String body = response.body();
        final int at = body.indexOf(ID_FIELD) + ID_FIELD.length();

        return body.substring(at, body.indexOf('"', at));
    }

    private HttpRequest.Builder request(final String path, final String subject) {

        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header(AUTHORIZATION, "Bearer " + tokens.mintForSubject(subject, USER));
    }
}
