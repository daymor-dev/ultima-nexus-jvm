/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Waits on a reactive call from a blocking caller, for a bounded time.
 *
 * <p>
 * A bridge that blocks a request thread on a reactive call must not wait for ever:
 * a stuck dependency would pin the thread until the process is restarted. Every
 * call-time bridge of the framework waits through this class. It fails with a
 * {@link CallBlockingException} after {@code ultima-nexus.call.timeout} (two
 * minutes by default), or after the timeout the caller passes for that one call.
 * On a thread that must not block (a Reactor {@code parallel} or Netty event-loop thread) it refuses at once with a
 * {@link BlockingOnNonBlockingThreadException}, before subscribing; {@link #bounded} is the non-blocking path.
 * The startup counterpart is {@code ultima-nexus.startup.timeout}.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # The longest a blocking bridge waits for one reactive call (default 2m):
 * ultima-nexus.call.timeout=30s
 * }
 *
 * {@snippet :
 *
 * Embedding vector = CallBlocking.await("the embedding", reactiveCall);
 *
 * Embedding quick = CallBlocking.await("the embedding", reactiveCall, Duration.ofSeconds(5));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CallBlocking {

    /** The property holding the call timeout. */
    public static final String TIMEOUT_PROPERTY = "ultima-nexus.call.timeout";

    /** The timeout applied when the property is not set. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(2);

    /** The name of the label parameter, for the null check. */
    private static final String WHAT_PARAMETER = "what";

    /** How much longer than the timeout the final blocking wait lasts. */
    private static final Duration BACKSTOP = Duration.ofSeconds(1);

    /** The timeout used when a call does not pass one. */
    private static final AtomicReference<Duration> DEFAULT = new AtomicReference<>(DEFAULT_TIMEOUT);

    private CallBlocking() {

        // Not instantiable
    }

    /**
     * The timeout a call without an explicit one waits.
     *
     * @return the timeout.
     */
    public static Duration defaultTimeout() {

        return DEFAULT.get();
    }

    /**
     * Sets the timeout a call without an explicit one waits. Spring applications set
     * {@value #TIMEOUT_PROPERTY} instead.
     *
     * @param  timeout                  the timeout, positive.
     * @throws IllegalArgumentException when the timeout is not positive.
     */
    public static void defaultTimeout(final Duration timeout) {

        DEFAULT.set(require(timeout));
    }

    /**
     * Resolves an optional per-instance timeout.
     *
     * @param  timeout the timeout of the caller, or {@code null} for none.
     * @return         the caller's timeout, or the default one.
     */
    public static Duration orDefault(final @Nullable Duration timeout) {

        return Optional.ofNullable(timeout).orElseGet(CallBlocking::defaultTimeout);
    }

    /** Restores {@link #DEFAULT_TIMEOUT}. */
    public static void resetDefaultTimeout() {

        DEFAULT.set(DEFAULT_TIMEOUT);
    }

    /**
     * Waits for a call with the default timeout.
     *
     * @param  <T>                   the call's result type.
     * @param  what                  what is awaited, for the failure message.
     * @param  work                  the call.
     * @return                       the result, or {@code null} when the call completes empty.
     * @throws CallBlockingException when the call does not complete within the timeout.
     */
    public static <T> @Nullable T await(final String what, final Mono<T> work) {

        return await(what, work, defaultTimeout());
    }

    /**
     * Waits for a call, failing when it takes longer than the timeout.
     *
     * @param  <T>                                  the call's result type.
     * @param  what                                 what is awaited, for the failure message.
     * @param  work                                 the call.
     * @param  timeout                              the longest to wait, positive.
     * @return                                      the result, or {@code null} when the call completes empty.
     * @throws CallBlockingException                when the call does not complete within the timeout.
     * @throws BlockingOnNonBlockingThreadException when called on a thread that must not block.
     * @throws IllegalArgumentException             when the timeout is not positive.
     */
    public static <T> @Nullable T await(final String what, final Mono<T> work, final Duration timeout) {

        Objects.requireNonNull(what, WHAT_PARAMETER);

        final Duration limit = require(timeout);

        if (Schedulers.isInNonBlockingThread()) {

            throw new BlockingOnNonBlockingThreadException(refusal(what), what);
        }

        // The operator names the timeout in the message; block(Duration) is the backstop that guarantees the
        // calling thread is released even if the operator's own timer never fires.
        try {

            return bounded(what, work, limit).block(limit.plus(BACKSTOP));
        } catch (final CallBlockingException timedOut) {

            throw timedOut;
        } catch (final IllegalStateException backstop) {

            if (isBlockingTimeout(backstop)) {

                throw new CallBlockingException(message(what, limit), what, limit, backstop);
            }
            throw backstop;
        }
    }

    /**
     * The non-blocking counterpart of {@link #await(String, Mono)}: the same bound, no waiting thread. Use it on a
     * reactive route, where blocking is refused.
     *
     * @param  <T>  the call's result type.
     * @param  what what is awaited, for the failure message.
     * @param  work the call.
     * @return      the call, failing with a {@link CallBlockingException} when it takes longer than the default
     *              timeout.
     */
    public static <T> Mono<T> bounded(final String what, final Mono<T> work) {

        return bounded(what, work, defaultTimeout());
    }

    /**
     * The non-blocking counterpart of {@link #await(String, Mono, Duration)}.
     *
     * @param  <T>                      the call's result type.
     * @param  what                     what is awaited, for the failure message.
     * @param  work                     the call.
     * @param  timeout                  the longest to wait, positive.
     * @return                          the call, failing with a {@link CallBlockingException} after the timeout.
     * @throws IllegalArgumentException when the timeout is not positive.
     */
    public static <T> Mono<T> bounded(final String what, final Mono<T> work, final Duration timeout) {

        Objects.requireNonNull(what, WHAT_PARAMETER);

        final Duration limit = require(timeout);

        return work.timeout(limit, Mono.error(() -> new CallBlockingException(message(what, limit), what, limit)));
    }

    private static String refusal(final String what) {

        return "Refused to block for "
            + what
            + " on the non-blocking thread '"
            + Thread.currentThread().getName()
            + "': waiting there would stall every request the thread serves. Stay reactive and use the non-blocking"
            + " path instead (CallBlocking.bounded(what, mono), or the reactive port), or run the blocking caller on"
            + " a servlet, boundedElastic or virtual thread.";
    }

    private static boolean isBlockingTimeout(final IllegalStateException failure) {

        final String reason = failure.getMessage();

        return reason != null && reason.startsWith("Timeout on blocking read");
    }

    private static Duration require(final Duration timeout) {

        Objects.requireNonNull(timeout, "timeout");

        if (timeout.isZero() || timeout.isNegative()) {

            throw new IllegalArgumentException(TIMEOUT_PROPERTY + " must be positive but was " + timeout);
        }
        return timeout;
    }

    private static String message(final String what, final Duration limit) {

        return "Gave up waiting for "
            + what
            + ": no answer within "
            + limit.toMillis()
            + "ms. Check the dependency behind it, raise "
            + TIMEOUT_PROPERTY
            + ", or pass a longer timeout for this call.";
    }
}
