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
import java.util.concurrent.atomic.AtomicInteger;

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
 * Proves, between three subjects holding the same role, that the change feed delivers the events of a note to the
 * subject a share opens it to, keeps delivering nothing to a stranger, and stops delivering to the invitee as soon
 * as the share is deleted, without the invitee reconnecting.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class LiveNoteGrantStreamFT {

    /** The role every caller holds, so only ownership and grants can separate them. */
    private static final String USER = "USER";

    /** The owner of the note. */
    private static final String ALICE = "grant-stream-alice";

    /** The subject the note is opened to. */
    private static final String BOB = "grant-stream-bob";

    /** A subject nobody invited. */
    private static final String CAROL = "grant-stream-carol";

    /** The status of a successful request. */
    private static final int OK = 200;

    /** The status of a created row. */
    private static final int CREATED = 201;

    /** The status of a successful request with no body. */
    private static final int NO_CONTENT = 204;

    /** The note collection. */
    private static final String NOTES = "/api/live-notes";

    /** The share collection. */
    private static final String SHARES = "/api/live-note-shares";

    /** The note change feed. */
    private static final String FEED = NOTES + "/stream";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The content type header. */
    private static final String CONTENT_TYPE = "Content-Type";

    /** The JSON content type. */
    private static final String JSON = "application/json";

    /** The field the created row's identifier follows. */
    private static final String ID_FIELD = "\"id\":\"";

    /** The text every event of a granted note carries. */
    private static final String GRANTED = "granted-";

    /** The text every event after the revoke carries. */
    private static final String REVOKED = "revoked-";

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

    /** Makes every update's text different. */
    private final AtomicInteger counter = new AtomicInteger();

    @Test
    void shouldDeliverGrantedNoteToItsGranteeUntilTheShareIsDeleted() throws IOException, InterruptedException {

        final List<String> aliceFeed = new CopyOnWriteArrayList<>();
        final List<String> bobFeed = new CopyOnWriteArrayList<>();
        final List<String> carolFeed = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> alice = listen(ALICE, aliceFeed);
        final CompletableFuture<Void> bob = listen(BOB, bobFeed);
        final CompletableFuture<Void> carol = listen(CAROL, carolFeed);

        try {

            final String note = post(ALICE, NOTES, "{\"text\":\"first\"}");
            final String share = post(ALICE, SHARES,
                "{\"note\":{\"id\":\"%s\"},\"inviter\":\"%s\",\"invitee\":\"%s\"}".formatted(note, ALICE, BOB));

            // The listeners subscribe asynchronously and a change committed before is not replayed, so keep updating
            // until the invitee has received one.
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                update(note, GRANTED);
                assertThat(String.join("\n", bobFeed)).contains(GRANTED);
            });
            assertThat(String.join("\n", aliceFeed)).contains(GRANTED);
            assertThat(String.join("\n", carolFeed)).doesNotContain(GRANTED);

            delete(ALICE, SHARES + '/' + share);

            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                update(note, REVOKED);
                assertThat(String.join("\n", aliceFeed)).contains(REVOKED);
            });
            assertThat(String.join("\n", bobFeed)).as("the invitee after the revoke").doesNotContain(REVOKED);
            assertThat(String.join("\n", carolFeed)).as("a stranger").doesNotContain(REVOKED).doesNotContain(GRANTED);
        } finally {

            alice.cancel(true);
            bob.cancel(true);
            carol.cancel(true);
        }
    }

    private void update(final String note, final String prefix) throws IOException, InterruptedException {

        final HttpRequest request = request(NOTES + '/' + note, ALICE).header(CONTENT_TYPE, JSON)
            .PUT(HttpRequest.BodyPublishers.ofString("{\"id\":\"%s\",\"text\":\"%s%d\",\"owner\":\"%s\"}"
                .formatted(note, prefix, counter.incrementAndGet(), ALICE)))
            .build();

        assertThat(http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(OK);
    }

    private void delete(final String subject, final String path) throws IOException, InterruptedException {

        final HttpRequest request = request(path, subject).DELETE().build();

        assertThat(http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isBetween(OK, NO_CONTENT);
    }

    private CompletableFuture<Void> listen(final String subject, final List<String> received) {

        return http.sendAsync(request(FEED, subject).build(), HttpResponse.BodyHandlers.ofLines())
            .thenAccept(response -> response.body().forEach(received::add));
    }

    private String post(final String subject, final String path, final String body)
        throws IOException, InterruptedException {

        final HttpRequest request
            = request(path, subject).header(CONTENT_TYPE, JSON).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        final HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(CREATED);

        final String created = response.body();
        final int at = created.indexOf(ID_FIELD) + ID_FIELD.length();

        return created.substring(at, created.indexOf('"', at));
    }

    private HttpRequest.Builder request(final String path, final String subject) {

        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header(AUTHORIZATION, "Bearer " + tokens.mintForSubject(subject, USER));
    }
}
