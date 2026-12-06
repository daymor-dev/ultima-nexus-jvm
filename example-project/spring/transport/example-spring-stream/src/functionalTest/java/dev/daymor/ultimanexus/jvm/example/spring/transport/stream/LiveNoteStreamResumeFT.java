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
 * End-to-end functional test proving a reconnecting stream client resumes from its {@code Last-Event-ID}.
 *
 * <p>
 * A client receives a note's event, disconnects, and two more notes are created while it is away. Reconnecting with the
 * id of the last event it saw, it receives exactly the two it missed, in order. A client resuming from a position the
 * feed can no longer replay is told to resynchronise with a {@code resync} event.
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
class LiveNoteStreamResumeFT {

    /** The role guarding the notes. */
    private static final String USER = "USER";

    /** The caller. */
    private static final String ALICE = "resume-alice";

    /** The note collection. */
    private static final String NOTES = "/api/live-notes";

    /** The note change feed. */
    private static final String FEED = NOTES + "/stream";

    /** The header a reconnecting client resumes with. */
    private static final String LAST_EVENT_ID = "Last-Event-ID";

    /** The prefix of the line carrying an event's id. */
    private static final String ID_LINE = "id:";

    /** The field the created note's identifier follows. */
    private static final String ID_FIELD = "\"id\":\"";

    /** A position no feed ever replays. */
    private static final String NEVER_REPLAYABLE = "1";

    /** How long a feed may take to deliver an event. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** How often the writes repeat while the listener subscribes. */
    private static final Duration POLL = Duration.ofMillis(500);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the caller's bearer token. */
    @Autowired
    private JwtTestFactory tokens;

    /** The HTTP client every request goes through. */
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void shouldReplayWhatTheClientMissedWhileDisconnected() throws IOException, InterruptedException {

        final List<String> first = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> listening = listen(null, first);
        final List<String> seen = new CopyOnWriteArrayList<>();

        try {

            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                seen.add(create());
                assertThat(String.join("\n", first)).contains(seen.getLast());
            });
        } finally {

            listening.cancel(true);
        }
        final String lastSeen = seen.getLast();
        final String resumeFrom = idOfEventFor(first, lastSeen);
        final String missedOne = create();
        final String missedTwo = create();
        final List<String> resumed = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> reconnected = listen(resumeFrom, resumed);

        try {

            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                final String text = String.join("\n", resumed);

                assertThat(text).contains(missedOne).contains(missedTwo);
                assertThat(text.indexOf(missedOne)).isLessThan(text.indexOf(missedTwo));
            });
            assertThat(String.join("\n", resumed)).doesNotContain(lastSeen);
        } finally {

            reconnected.cancel(true);
        }
    }

    @Test
    void shouldTellClientResumingFromUnreplayablePositionToResynchronise() {

        final List<String> received = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> listening = listen(NEVER_REPLAYABLE, received);

        try {

            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                final String text = String.join("\n", received);

                assertThat(text).contains("event:resync").contains("replay-window-exceeded");
            });
        } finally {

            listening.cancel(true);
        }
    }

    // The id line precedes the data line of the same event.
    private static String idOfEventFor(final List<String> lines, final String noteId) {

        for (int at = 0; at < lines.size(); at++) {

            if (lines.get(at).startsWith("data:") && lines.get(at).contains(noteId)) {

                for (int back = at; back >= 0; back--) {

                    if (lines.get(back).startsWith(ID_LINE)) {

                        return lines.get(back).substring(ID_LINE.length()).trim();
                    }
                }
            }
        }
        throw new IllegalStateException("no event for " + noteId);
    }

    private CompletableFuture<Void> listen(final String lastEventId, final List<String> received) {

        final HttpRequest.Builder request = request(FEED);

        if (lastEventId != null) {

            request.header(LAST_EVENT_ID, lastEventId);
        }
        return http.sendAsync(request.build(), HttpResponse.BodyHandlers.ofLines())
            .thenAccept(response -> response.body().forEach(received::add));
    }

    private String create() throws IOException, InterruptedException {

        final HttpRequest request = request(NOTES).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"Call the carrier\"}"))
            .build();
        final String body = http.send(request, HttpResponse.BodyHandlers.ofString()).body();
        final int at = body.indexOf(ID_FIELD) + ID_FIELD.length();

        return body.substring(at, body.indexOf('"', at));
    }

    private HttpRequest.Builder request(final String path) {

        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Authorization", "Bearer " + tokens.mintForSubject(ALICE, USER));
    }
}
