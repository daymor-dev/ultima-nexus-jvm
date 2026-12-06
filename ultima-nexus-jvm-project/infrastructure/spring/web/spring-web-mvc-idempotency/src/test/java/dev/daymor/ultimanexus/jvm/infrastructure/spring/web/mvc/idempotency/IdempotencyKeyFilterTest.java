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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests {@link IdempotencyKeyFilter}: the replay of a repeated key, the refusal of a key reused with another body,
 * and that a caller is never answered with the response stored for another caller.
 */
class IdempotencyKeyFilterTest {

    /** The route under test. */
    private static final String PATH = "/api/items";

    /** The key the clients send. */
    private static final String KEY = "key-1";

    /** The request body of the first attempt. */
    private static final String BODY = "{\"name\":\"a\"}";

    /** The first caller. */
    private static final String ALICE = "alice";

    /** The second caller. */
    private static final String BOB = "bob";

    /** The body the handler answers on its first call. */
    private static final String FIRST_ANSWER = "answer-1";

    /** A request body that differs from the first. */
    private static final String OTHER_BODY = "{\"name\":\"b\"}";

    /** The body the handler answers on its second call. */
    private static final String SECOND_ANSWER = "answer-2";

    /** The status of a duplicate that arrives while the first request runs. */
    private static final int CONFLICT = 409;

    /** The longest a test waits for the other thread. */
    private static final long WAIT_SECONDS = 10;

    /** The status a refused reuse answers. */
    private static final int UNPROCESSABLE = 422;

    /** The start of the problem code member. */
    private static final String CODE = "\"code\":\"";

    /** The closing quote of a string member. */
    private static final String QUOTE = "\"";

    @Test
    @DisplayName("Should replay the stored response when the same caller repeats the key and body")
    void shouldReplayWhenSameCallerRepeatsKeyAndBody() throws ServletException, IOException, NoSuchMethodException {

        final Handler handler = new Handler();
        final IdempotencyKeyFilter filter = filter();

        final MockHttpServletResponse first = run(filter, handler, request(PATH, BODY, ALICE));
        final MockHttpServletResponse second = run(filter, handler, request(PATH, BODY, ALICE));

        assertThat(handler.calls).as("the second attempt did not run").hasValue(1);
        assertThat(second.getContentAsString()).isEqualTo(first.getContentAsString()).isEqualTo(FIRST_ANSWER);
    }

    @Test
    @DisplayName("Should never answer a caller with the response stored for another caller using the same key")
    void shouldKeepCallersApart() throws ServletException, IOException, NoSuchMethodException {

        final Handler handler = new Handler();
        final IdempotencyKeyFilter filter = filter();

        final MockHttpServletResponse alice = run(filter, handler, request(PATH, BODY, ALICE));
        final MockHttpServletResponse bob = run(filter, handler, request(PATH, BODY, BOB));

        assertThat(handler.calls).as("bob's request ran, it was not answered from alice's").hasValue(2);
        assertThat(alice.getContentAsString()).isEqualTo(FIRST_ANSWER);
        assertThat(bob.getContentAsString()).isEqualTo(SECOND_ANSWER);
    }

    @Test
    @DisplayName("Should not tell another caller that a key was reused with a different body")
    void shouldNotRefuseOtherCallerForKeyItNeverUsed() throws ServletException, IOException, NoSuchMethodException {

        final Handler handler = new Handler();
        final IdempotencyKeyFilter filter = filter();

        run(filter, handler, request(PATH, BODY, ALICE));
        final MockHttpServletResponse bob = run(filter, handler, request(PATH, OTHER_BODY, BOB));

        assertThat(bob.getStatus()).isNotEqualTo(UNPROCESSABLE);
        assertThat(handler.calls).hasValue(2);
    }

    @Test
    @DisplayName("Should refuse with 422 when the same caller reuses the key with a different body")
    void shouldRefuseWhenSameCallerReusesKeyWithDifferentBody()
        throws ServletException, IOException, NoSuchMethodException {

        final Handler handler = new Handler();
        final IdempotencyKeyFilter filter = filter();

        run(filter, handler, request(PATH, BODY, ALICE));
        final MockHttpServletResponse reused = run(filter, handler, request(PATH, OTHER_BODY, ALICE));

        assertThat(handler.calls).hasValue(1);
        assertThat(reused.getStatus()).isEqualTo(UNPROCESSABLE);
        assertThat(reused.getContentAsString()).contains(CODE + InFlightKeys.KEY_REUSED_CODE + QUOTE);
    }

    @Test
    @DisplayName("Should keep the same key apart per path")
    void shouldKeepPathsApart() throws ServletException, IOException, NoSuchMethodException {

        final Handler handler = new Handler();
        final IdempotencyKeyFilter filter = filter();

        run(filter, handler, request(PATH, BODY, ALICE));
        run(filter, handler, request("/api/other", BODY, ALICE));

        assertThat(handler.calls).hasValue(2);
    }

    @Test
    @DisplayName("Should answer 409 and run nothing when the same caller repeats a key whose first request still runs")
    void shouldRefuseDuplicateWhileFirstRequestIsRunning() throws Exception {

        final IdempotencyKeyFilter filter = filter();
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch finish = new CountDownLatch(1);
        final Handler slow = new Handler(started, finish);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

            try {

                final Future<MockHttpServletResponse> first
                    = executor.submit(() -> run(filter, slow, request(PATH, BODY, ALICE)));
                assertThat(started.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();

                final MockHttpServletResponse duplicate = run(filter, new Handler(), request(PATH, BODY, ALICE));

                assertThat(duplicate.getStatus()).isEqualTo(CONFLICT);
                assertThat(duplicate.getContentAsString()).contains("outstanding")
                    .contains(CODE + InFlightKeys.IN_FLIGHT_CODE + QUOTE);
                assertThat(duplicate.getHeader("Retry-After")).isNotNull();
                finish.countDown();
                assertThat(first.get(WAIT_SECONDS, TimeUnit.SECONDS).getContentAsString()).isEqualTo(FIRST_ANSWER);
                assertThat(slow.calls).as("exactly one request ran").hasValue(1);

                final Handler replay = new Handler();
                final MockHttpServletResponse after = run(filter, replay, request(PATH, BODY, ALICE));
                assertThat(after.getContentAsString()).as("once finished the key replays").isEqualTo(FIRST_ANSWER);
                assertThat(replay.calls).hasValue(0);
            } finally {

                finish.countDown();
            }
        }
    }

    @Test
    @DisplayName("Should not hold back another caller's request with the same key while the first runs")
    void shouldNotCollideAcrossCallersWhileFirstRequestIsRunning() throws Exception {

        final IdempotencyKeyFilter filter = filter();
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch finish = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

            try {

                executor.submit(() -> run(filter, new Handler(started, finish), request(PATH, BODY, ALICE)));
                assertThat(started.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();

                final Handler bobs = new Handler();
                final MockHttpServletResponse bob = run(filter, bobs, request(PATH, BODY, BOB));

                assertThat(bob.getStatus()).isNotEqualTo(CONFLICT);
                assertThat(bobs.calls).hasValue(1);
            } finally {

                finish.countDown();
            }
        }
    }

    @Test
    @DisplayName("Should release the key when the request fails, so a retry can run")
    void shouldReleaseKeyWhenTheRequestFails() throws Exception {

        final IdempotencyKeyFilter filter = filter();
        final FilterChain failing = (servletRequest, servletResponse) -> {

            throw new IOException("boom");
        };

        assertThatThrownBy(() -> run(filter, failing, request(PATH, BODY, ALICE))).isInstanceOf(IOException.class);

        final Handler retry = new Handler();
        run(filter, retry, request(PATH, BODY, ALICE));
        assertThat(retry.calls).as("the failed request did not keep the key").hasValue(1);
    }

    private static IdempotencyKeyFilter filter() throws NoSuchMethodException {

        final HandlerMethod marked = new HandlerMethod(new Controller(), Controller.class.getDeclaredMethod("write"));
        final HandlerMapping mapping = request -> new HandlerExecutionChain(marked);

        return new IdempotencyKeyFilter(List.of(mapping), new MapStore());
    }

    private static MockHttpServletRequest request(final String path, final String body, final String caller) {

        final MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.addHeader(IdempotencyKeyFilter.IDEMPOTENCY_KEY_HEADER, KEY);
        final Principal principal = () -> caller;
        request.setUserPrincipal(principal);
        return request;
    }

    private static MockHttpServletResponse run(
        final IdempotencyKeyFilter filter, final FilterChain chain, final MockHttpServletRequest request)
        throws ServletException, IOException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    /** The downstream handler: counts its calls and answers a body naming the call. */
    private static final class Handler implements FilterChain {

        /** The number of times the handler ran. */
        private final AtomicInteger calls = new AtomicInteger();

        /** Signalled when the handler starts, or {@code null}. */
        private final CountDownLatch started;

        /** The handler waits for it before answering, or {@code null}. */
        private final CountDownLatch finish;

        Handler() {

            this(null, null);
        }

        Handler(final CountDownLatch startedSignal, final CountDownLatch finishGate) {

            this.started = startedSignal;
            this.finish = finishGate;
        }

        @Override
        public void doFilter(final ServletRequest request, final ServletResponse response) throws IOException {

            final int call = calls.incrementAndGet();

            if (started != null && finish != null) {

                started.countDown();
                awaitFinish();
            }
            response.getWriter().write("answer-" + call);
        }

        private void awaitFinish() {

            try {

                finish.await(WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (final InterruptedException ex) {

                Thread.currentThread().interrupt();
            }
        }
    }

    /** A store holding the entries in a map. */
    private static final class MapStore implements IdempotencyStore {

        /** The remembered responses. */
        private final Map<String, CachedIdempotentResponse> entries = new HashMap<>();

        /** The claims of the running requests. */
        private final InFlightKeys claims
            = new InFlightKeys(InFlightKeys.DEFAULT_TIMEOUT, InFlightKeys.DEFAULT_MAX_ENTRIES);

        @Override
        public InFlightKeys.Outcome claim(final String idempotencyKey) {

            return claims.acquire(idempotencyKey);
        }

        @Override
        public void release(final String idempotencyKey) {

            claims.release(idempotencyKey);
        }

        @Override
        public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

            return Optional.ofNullable(entries.get(idempotencyKey));
        }

        @Override
        public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

            entries.put(idempotencyKey, response);
        }
    }

    /** A controller with one marked write. */
    static final class Controller {

        /** A marked write. */
        @Idempotent
        void write() {

            // No behaviour: only the annotation matters.
        }
    }
}
