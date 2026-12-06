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
import java.util.ArrayList;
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
 * End-to-end functional test proving that {@code @Secured} holds over the live change feed.
 *
 * <p>
 * The feed is an open Server-Sent Events response, so the admitted case reads it on a background thread and asserts
 * on the lines received. The refusal cases ask for the feed with no token and with a token for another role. Asserting
 * the admitted subscriber alongside each refusal matters: a feed that refused everyone would pass every negative case
 * on its own.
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
class LiveMemoStreamSecurityFT {

    /** The role guarding the memos. */
    private static final String USER = "USER";

    /** A role no memo operation admits. */
    private static final String STRANGER = "STRANGER";

    /** The subject the tests act as. */
    private static final String ALICE = "stream-alice";

    /** The memo collection. */
    private static final String MEMOS = "/api/live-memos";

    /** The memo change feed. */
    private static final String FEED = MEMOS + "/stream";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The status of a request the security chain does not authenticate. */
    private static final int UNAUTHORIZED = 401;

    /** The status of an authenticated caller lacking the role. */
    private static final int FORBIDDEN = 403;

    /** The status of a created memo. */
    private static final int CREATED = 201;

    /** The field the created memo's identifier follows. */
    private static final String ID_FIELD = "\"id\":\"";

    /** How long a feed may take to deliver an event. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** How often the writes repeat while the listener subscribes. */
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
    void shouldRefuseFeedWithoutToken() throws IOException, InterruptedException {

        assertThat(statusOf(HttpRequest.newBuilder(uri(FEED)).build())).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRefuseFeedToCallerWithoutTheRole() throws IOException, InterruptedException {

        assertThat(statusOf(request(FEED, STRANGER, ALICE).build())).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldDeliverChangesToCallerWithTheRole() throws IOException, InterruptedException {

        final List<String> received = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> listening
            = http.sendAsync(request(FEED, USER, ALICE).build(), HttpResponse.BodyHandlers.ofLines())
                .thenAccept(response -> response.body().forEach(received::add));
        final List<String> created = new ArrayList<>();

        try {

            // The listener subscribes asynchronously, so keep writing until it has seen a memo: events committed
            // before it subscribed are not replayed.
            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                created.add(create(ALICE));
                assertThat(String.join("\n", received)).contains(created.getLast());
            });
        } finally {

            listening.cancel(true);
        }
    }

    private String create(final String subject) throws IOException, InterruptedException {

        final HttpRequest request = request(MEMOS, USER, subject).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"Call the carrier\"}"))
            .build();
        final HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(CREATED);

        final String body = response.body();
        final int at = body.indexOf(ID_FIELD) + ID_FIELD.length();

        return body.substring(at, body.indexOf('"', at));
    }

    private int statusOf(final HttpRequest request) throws IOException, InterruptedException {

        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpRequest.Builder request(final String path, final String role, final String subject) {

        return HttpRequest.newBuilder(uri(path))
            .header(AUTHORIZATION, "Bearer " + tokens.mintForSubject(subject, role));
    }

    private URI uri(final String path) {

        return URI.create("http://localhost:" + port + path);
    }
}
