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
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

/**
 * Replays a stored bulk response for a repeated {@code Idempotency-Key},
 * scoped to the caller.
 *
 * <p>
 * Runs in the dispatcher, after every servlet filter, so
 * {@link HttpServletRequest#getUserPrincipal()} is the authenticated
 * principal whether or not the application uses Spring Security and
 * wherever it registered the security chain. The store key is the SHA-256
 * of the caller ({@code user:<name>}), the HTTP method, the request path
 * and the key, so it carries no user name and fits any persistent store's
 * key column.
 * </p>
 *
 * <p>
 * A request without an authenticated principal is never replayed and never
 * stored: nothing separates one unauthenticated caller from another, and
 * serving a stored response to a different client is the cross-client leak
 * the Idempotency-Key draft warns about (it asks for a composite key built
 * from client-specific attributes). Such a request simply runs, as if it
 * carried no key.
 * </p>
 *
 * <p>
 * A hit with the same body hash writes the stored response with
 * {@code Cache-Control: no-store}; a hit with another body hash answers
 * {@code 422 Unprocessable Content}. In both cases the handler does not run.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkIdempotencyFilter
 * @since  0.9.0
 */
public final class BulkIdempotencyInterceptor implements HandlerInterceptor {

    /** Prefix of the caller marker for an authenticated principal. */
    private static final String USER_PREFIX = "user:";

    /** Separator of the parts of the derived store key. */
    private static final String SEPARATOR = "\n";

    /** Seconds a refused duplicate is told to wait before it retries with the same key. */
    private static final String RETRY_AFTER_SECONDS = "1";

    /** Value of the {@code Cache-Control} header on replayed responses. */
    private static final String CACHE_CONTROL_NO_STORE = "no-store";

    /** Problem body of a key reused with a different request body. */
    private static final String REUSED_BODY
        = "{\"type\":\"about:blank\",\"title\":\"Idempotency key reused with a different request body\","
            + "\"status\":422,\"code\":\""
            + InFlightKeys.KEY_REUSED_CODE
            + "\"}";

    /** The persistence store consulted. */
    private final IdempotencyStore idempotencyStore;

    /**
     * Creates an interceptor backed by the supplied store.
     *
     * @param idempotencyStore the persistence store (never {@code null}).
     */
    public BulkIdempotencyInterceptor(final IdempotencyStore idempotencyStore) {

        this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotencyStore");
    }

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler)
        throws IOException {

        final Object attribute = request.getAttribute(BulkIdempotencyState.ATTRIBUTE);

        if (attribute instanceof final BulkIdempotencyState state) {

            return proceed(request, response, state);
        }
        return true;
    }

    private boolean proceed(
        final HttpServletRequest request, final HttpServletResponse response, final BulkIdempotencyState state)
        throws IOException {

        final Principal principal = request.getUserPrincipal();

        if (principal == null) {

            return true;
        }
        final String storeKey = storeKey(principal, request, state.getIdempotencyKey());
        final Optional<CachedIdempotentResponse> cached = idempotencyStore.lookup(storeKey);

        if (cached.isPresent()) {

            state.markReplayed();
            replay(response, cached.get(), state.getBodyHash());
            return false;
        }
        return hold(response, state, storeKey);
    }

    // A duplicate that arrives while the first request of its key still runs has nothing to replay yet: it is refused
    // (409, as the Idempotency-Key draft asks) instead of running a second time. The filter releases the hold.
    private boolean hold(final HttpServletResponse response, final BulkIdempotencyState state, final String storeKey)
        throws IOException {

        final InFlightKeys.Outcome outcome = idempotencyStore.claim(storeKey);

        if (outcome == InFlightKeys.Outcome.ACQUIRED) {

            state.setStoreKey(storeKey);
            state.markHoldingKey();
            return true;
        }
        state.markReplayed();
        refuse(response, outcome);
        return false;
    }

    private static void refuse(final HttpServletResponse response, final InFlightKeys.Outcome outcome)
        throws IOException {

        final boolean duplicate = outcome == InFlightKeys.Outcome.DUPLICATE;
        final HttpStatus status;
        final String title;
        final String code;

        if (duplicate) {

            status = HttpStatus.CONFLICT;
            title = "A request is outstanding for this Idempotency-Key";
            code = InFlightKeys.IN_FLIGHT_CODE;
        } else {

            status = HttpStatus.SERVICE_UNAVAILABLE;
            title = "Too many Idempotency-Key requests are running";
            code = InFlightKeys.SATURATED_CODE;
        }
        response.reset();
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
        response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        response.getOutputStream()
            .write(("{\"type\":\"about:blank\",\"title\":\""
                + title
                + "\",\"status\":"
                + status.value()
                + ",\"code\":\""
                + code
                + "\"}").getBytes(StandardCharsets.UTF_8));
    }

    private static void replay(
        final HttpServletResponse response, final CachedIdempotentResponse cached, final String incomingBodyHash)
        throws IOException {

        final String storedHash = cached.requestBodyHash();
        response.reset();
        response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);

        if (storedHash != null && !storedHash.equals(incomingBodyHash)) {

            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getOutputStream().write(REUSED_BODY.getBytes(StandardCharsets.UTF_8));
            return;
        }
        final String contentType = cached.contentType();
        response.setStatus(cached.status());

        if (contentType == null) {

            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        } else {

            response.setContentType(contentType);
        }
        response.getOutputStream().write(cached.bodyBytes());
    }

    private static
        String storeKey(final Principal principal, final HttpServletRequest request, final String idempotencyKey) {

        return BulkIdempotencyFilter.sha256Hex(
            String
                .join(SEPARATOR, USER_PREFIX + principal.getName(), request.getMethod(), request.getRequestURI(),
                    idempotencyKey)
                .getBytes(StandardCharsets.UTF_8));
    }
}
