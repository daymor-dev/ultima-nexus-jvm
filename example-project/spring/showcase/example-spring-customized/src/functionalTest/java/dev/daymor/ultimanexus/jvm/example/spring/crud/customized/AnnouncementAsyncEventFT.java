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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional coverage of the one aspect of {@code @Events(async = true)} the
 * generated suite cannot assert: that delivery reaches the application's own
 * consumer <em>off the request thread</em>.
 *
 * <p>
 * The generated {@code AnnouncementFT} already proves every lifecycle event fires
 * after commit — its recorder observes synchronous and asynchronous entities
 * alike. What remains entity-specific is the delivery thread: the hand-written
 * {@link AnnouncementEventRecorder} carries {@code @OnEntityEvent}, whose
 * {@code @Async("ultimaNexusEventExecutor")} moves the consumer onto the event
 * executor. This test asserts exactly that hand-off and nothing the generator
 * already covers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class AnnouncementAsyncEventFT {

    /** The HTTP base path for the generated announcement controller. */
    private static final String ANNOUNCEMENTS_PATH = "/api/announcements";

    /** Request-body key for the announcement headline. */
    private static final String HEADLINE_KEY = "headline";

    /** The headline the created announcement carries. */
    private static final String HEADLINE = "Async delivery";

    /** The thread-name prefix the framework's event executor stamps. */
    private static final String EVENT_THREAD_PREFIX = "un-events-";

    /** Seconds to await an off-thread delivery before failing. */
    private static final long AWAIT_SECONDS = 5L;

    /** HTTP 201 CREATED. */
    private static final int HTTP_CREATED = 201;

    /** The RestTestClient autowired into the test. */
    @Autowired
    private RestTestClient client;

    /** The hand-written asynchronous after-commit event recorder. */
    @Autowired
    private AnnouncementEventRecorder recorder;

    @BeforeEach
    void resetRecorder() {

        recorder.reset();
    }

    @Test
    void shouldDeliverEventOffTheRequestThreadWhenEventsAreAsync() throws InterruptedException {

        client.post()
            .uri(ANNOUNCEMENTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(HEADLINE_KEY, HEADLINE))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_CREATED);

        assertThat(recorder.awaitNext(AWAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        assertThat(recorder.lastThreadName()).startsWith(EVENT_THREAD_PREFIX);
    }
}
