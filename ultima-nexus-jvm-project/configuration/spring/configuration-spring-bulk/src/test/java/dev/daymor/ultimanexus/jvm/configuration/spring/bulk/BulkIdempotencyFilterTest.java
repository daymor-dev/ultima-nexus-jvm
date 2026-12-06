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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.ServletResponseWrapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link BulkIdempotencyFilter} with its {@link BulkIdempotencyInterceptor}: replay of a repeated key, isolation
 * of callers, refusal of a key reused with
 * another body, and what is and is not remembered.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkIdempotencyFilterTest {

    /** The bulk route under test. */
    private static final String BULK = "/api/items/bulk";

    /** The key the clients send. */
    private static final String KEY = "key-1";

    /** The body of the first attempt. */
    private static final String BODY = "{\"items\":[1]}";

    /** A different body. */
    private static final String OTHER_BODY = "{\"items\":[2]}";

    /** The first caller. */
    private static final String ALICE = "alice";

    /** The second caller. */
    private static final String BOB = "bob";

    /** Status of an unprocessable request. */
    private static final int UNPROCESSABLE = 422;

    /** The start of the problem code member. */
    private static final String CODE = "\"code\":\"";

    /** The closing quote of a string member. */
    private static final String QUOTE = "\"";

    /** Status of a refused request. */
    private static final int BAD_REQUEST = 400;

    /** Status of a successful request. */
    private static final int OK = 200;

    /** The cache-control header name. */
    private static final String CACHE_CONTROL = "Cache-Control";

    /** The no-store directive. */
    private static final String NO_STORE = "no-store";

    /** The usual key column width of a persistent store. */
    private static final int COLUMN_LIMIT = 255;

    /** The POST method. */
    private static final String POST = "POST";

    /** Header carrying the body the handler saw. */
    private static final String SEEN_BODY = "X-Seen-Body";

    /** The first handler answer. */
    private static final String ANSWER_1 = "answer-1";

    /** The second handler answer. */
    private static final String ANSWER_2 = "answer-2";

    /** Three handler runs. */
    private static final int THREE_RUNS = 3;

    /** The status of a duplicate that arrives while the first request runs. */
    private static final int CONFLICT = 409;

    /** The longest a test waits for the other thread. */
    private static final long WAIT_SECONDS = 10;

    /** Counts handler executions. */
    private final AtomicInteger executions = new AtomicInteger();

    /** The status the handler answers. */
    private int handlerStatus = OK;

    /** Signalled when the handler starts, when a test holds it. */
    private @Nullable CountDownLatch handlerStarted;

    /** The handler waits for it before answering, when a test holds it. */
    private @Nullable CountDownLatch handlerGate;

    /** The store, recording what the filter put into it. */
    private final MapStore store = new MapStore();

    /** The interceptor completing the filter. */
    private final BulkIdempotencyInterceptor interceptor = new BulkIdempotencyInterceptor(store);

    /** System under test. */
    private final BulkIdempotencyFilter filter = new BulkIdempotencyFilter(store, "/bulk");

    @Test
    void shouldAnswerConflictAndRunNothingWhenSameCallerRepeatsKeyWhileFirstStillRuns() throws Exception {

        handlerStarted = new CountDownLatch(1);
        handlerGate = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

            try {

                final Future<MockHttpServletResponse> first
                    = executor.submit(() -> send(request(POST, ALICE, KEY, BODY)));
                assertThat(handlerStarted.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();

                final MockHttpServletResponse duplicate = send(request(POST, ALICE, KEY, BODY));

                assertThat(duplicate.getStatus()).isEqualTo(CONFLICT);
                assertThat(duplicate.getContentAsString()).contains("outstanding")
                    .contains(CODE + InFlightKeys.IN_FLIGHT_CODE + QUOTE);
                assertThat(duplicate.getHeader("Retry-After")).isNotNull();
                handlerGate.countDown();
                assertThat(first.get(WAIT_SECONDS, TimeUnit.SECONDS).getContentAsString()).isEqualTo(ANSWER_1);
                assertThat(executions).as("exactly one request ran").hasValue(1);
                assertThat(send(request(POST, ALICE, KEY, BODY)).getContentAsString()).as("then it replays")
                    .isEqualTo(ANSWER_1);
            } finally {

                handlerGate.countDown();
            }
        }
    }

    @Test
    void shouldNotHoldBackAnotherCallerWhileTheFirstCallersRequestRuns() throws Exception {

        handlerStarted = new CountDownLatch(1);
        handlerGate = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {

            try {

                executor.submit(() -> send(request(POST, ALICE, KEY, BODY)));
                assertThat(handlerStarted.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
                handlerGate.countDown();

                final MockHttpServletResponse bob = send(request(POST, BOB, KEY, BODY));

                assertThat(bob.getStatus()).isNotEqualTo(CONFLICT);
            } finally {

                handlerGate.countDown();
            }
        }
    }

    @Test
    void shouldReplayTheStoredResponseForTheSameCallerKeyAndBody() throws Exception {

        send(request(POST, ALICE, KEY, BODY));
        final MockHttpServletResponse second = send(request(POST, ALICE, KEY, BODY));

        assertThat(List.of(executions.get(), second.getContentAsString(), second.getHeader(CACHE_CONTROL)))
            .containsExactly(1, ANSWER_1, NO_STORE);
    }

    @Test
    void shouldNeverShowOneCallersResponseToAnother() throws Exception {

        send(request(POST, ALICE, KEY, BODY));
        final MockHttpServletResponse bobs = send(request(POST, BOB, KEY, BODY));

        assertThat(List.of(executions.get(), bobs.getContentAsString())).containsExactly(2, ANSWER_2);
    }

    @Test
    void shouldNeverReplayOrStoreForAnUnauthenticatedCaller() throws Exception {

        send(request(POST, null, KEY, BODY));
        final MockHttpServletResponse again = send(request(POST, null, KEY, BODY));

        assertThat(List.of(executions.get(), again.getContentAsString(), store.entries.size())).containsExactly(2,
            ANSWER_2, 0);
    }

    @Test
    void shouldNotShareTheKeyAcrossMethodsOrPaths() throws Exception {

        send(request(POST, ALICE, KEY, BODY));
        send(request("PUT", ALICE, KEY, BODY));
        final MockHttpServletRequest otherPath = request(POST, ALICE, KEY, BODY);
        otherPath.setRequestURI("/api/other/bulk");
        send(otherPath);

        assertThat(executions).hasValue(THREE_RUNS);
    }

    @Test
    void shouldRefuseTheSameKeyWithDifferentBody() throws Exception {

        send(request(POST, ALICE, KEY, BODY));
        final MockHttpServletResponse refused = send(request(POST, ALICE, KEY, OTHER_BODY));

        assertThat(List.of(executions.get(), refused.getStatus(), refused.getHeader(CACHE_CONTROL))).containsExactly(1,
            UNPROCESSABLE, NO_STORE);
        assertThat(refused.getContentAsString()).contains(CODE + InFlightKeys.KEY_REUSED_CODE + QUOTE);
    }

    @Test
    void shouldNotRememberAnErrorResponse() throws Exception {

        handlerStatus = BAD_REQUEST;
        send(request(POST, ALICE, KEY, BODY));
        handlerStatus = OK;
        final MockHttpServletResponse retried = send(request(POST, ALICE, KEY, BODY));

        assertThat(List.of(executions.get(), retried.getStatus())).containsExactly(2, OK);
    }

    @Test
    void shouldHandOnTheBodyUnchangedWhenRunning() throws Exception {

        final MockHttpServletResponse response = send(request(POST, ALICE, KEY, BODY));

        assertThat(response.getHeader(SEEN_BODY)).isEqualTo(BODY);
    }

    @Test
    void shouldKeepStoreKeysFreeOfCallerNamesAndWithinColumnLimits() throws Exception {

        send(request(POST, ALICE, KEY, BODY));

        assertThat(store.entries.keySet()).singleElement()
            .satisfies(stored -> assertThat(stored).doesNotContain(ALICE, KEY).hasSizeLessThanOrEqualTo(COLUMN_LIMIT));
    }

    private
        MockHttpServletRequest request(final String method, final String user, final String key, final String body) {

        final MockHttpServletRequest request = new MockHttpServletRequest(method, BULK);
        request.setRequestURI(BULK);
        request.addHeader("Idempotency-Key", key);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));

        if (user != null) {

            request.setUserPrincipal(() -> user);
        }
        return request;
    }

    private MockHttpServletResponse send(final MockHttpServletRequest request) throws ServletException, IOException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        final Principal principal = request.getUserPrincipal();
        // The principal is only attached below the filter, as Spring Security's chain does when it is registered
        // after the filter: the filter must not depend on it.
        request.setUserPrincipal(null);
        final FilterChain chain = (servletRequest, servletResponse) -> handle((HttpServletRequest) servletRequest,
            servletResponse, principal);
        filter.doFilter(request, response, chain);
        return response;
    }

    // The interceptor and the handler, below the filter, with the principal attached the way Spring Security would.
    private void handle(
        final HttpServletRequest servletRequest, final ServletResponse servletResponse, final Principal principal)
        throws IOException {

        final HttpServletRequest authenticated = new HttpServletRequestWrapper(servletRequest) {

            @Override
            public Principal getUserPrincipal() {

                return principal;
            }
        };

        if (!interceptor.preHandle(authenticated, (HttpServletResponse) servletResponse, new Object())) {

            return;
        }
        final int run = executions.incrementAndGet();
        holdIfAsked();
        final MockHttpServletResponse target = (MockHttpServletResponse) unwrap(servletResponse);
        target.setHeader(SEEN_BODY, new String(servletRequest.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        ((HttpServletResponse) servletResponse).setStatus(handlerStatus);
        servletResponse.getOutputStream().write(("answer-" + run).getBytes(StandardCharsets.UTF_8));
    }

    private void holdIfAsked() {

        if (handlerStarted == null || handlerGate == null) {

            return;
        }
        handlerStarted.countDown();

        try {

            handlerGate.await(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (final InterruptedException ex) {

            Thread.currentThread().interrupt();
        }
    }

    private static ServletResponse unwrap(final ServletResponse response) {

        ServletResponse current = response;

        while (current instanceof final ServletResponseWrapper wrapper) {

            current = wrapper.getResponse();
        }
        return current;
    }

    /** In-memory store that exposes its entries. */
    private static final class MapStore implements IdempotencyStore {

        /** The entries by store key. */
        private final Map<String, CachedIdempotentResponse> entries = new ConcurrentHashMap<>();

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
}
