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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Collects a reactive result for a frontend view that can only render a value it already holds.
 *
 * <p>
 * The neutral {@code FrontendDataAccessor} seam is synchronous because the UI models behind it are:
 * a Vaadin component tree and an htmx template are both rendered from a value, not subscribed to.
 * A reactive stack's service answers with a {@link Flow.Publisher} instead, so the generated
 * accessor collects it here rather than each view learning how.
 * </p>
 *
 * <p>
 * The caller waits on its own thread, so it must be one that may block: a servlet, a
 * {@code boundedElastic} or a virtual thread. On a thread that must not block (a Netty
 * event-loop or Reactor {@code parallel} thread) the bridge refuses at once with a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.BlockingOnNonBlockingThreadException},
 * before it subscribes, because blocking there stalls every other request the loop serves.
 * A reactive route calls the reactive service directly instead.
 * </p>
 *
 * <p>
 * Every wait is bounded: a publisher that does not complete within
 * {@code ultima-nexus.call.timeout} (two minutes by default) fails the call with a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException}
 * instead of pinning the thread. Each method has an overload taking the timeout for
 * that one call.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public List<TrackEntity> findAll() {
 *
 *     return ReactiveFrontendBridge.collect(delegate.findAll());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveNotFoundGuard
 * @since  0.9.0
 */
public final class ReactiveFrontendBridge {

    /** What the failure names as awaited. */
    private static final String AWAITED = "the reactive result";

    private ReactiveFrontendBridge() {

        // Not instantiable
    }

    /**
     * Collects every element the publisher emits into a list, waiting at most the call timeout.
     *
     * {@snippet :
     *
     * List<TrackEntity> tracks = ReactiveFrontendBridge.collect(delegate.findAll());
     * }
     *
     * @param  <T>       The element type.
     * @param  publisher the reactive result to collect.
     * @return           the emitted elements, empty when the publisher completes without one.
     */
    public static <T> List<T> collect(final Flow.Publisher<T> publisher) {

        return collect(publisher, CallBlocking.defaultTimeout());
    }

    /**
     * Collects every element the publisher emits into a list, waiting at most the given time.
     *
     * @param  <T>       The element type.
     * @param  publisher the reactive result to collect.
     * @param  timeout   the longest to wait for the publisher to complete.
     * @return           the emitted elements, empty when the publisher completes without one.
     */
    public static <T> List<T> collect(final Flow.Publisher<T> publisher, final Duration timeout) {

        return CallBlocking.await(AWAITED, ReactorFlow.toFlux(publisher).collectList(), timeout);
    }

    /**
     * Awaits the single element the publisher emits, waiting at most the call timeout.
     *
     * {@snippet :
     *
     * TrackEntity track = ReactiveFrontendBridge.await(delegate.findById(id));
     * }
     *
     * @param  <T>       The element type.
     * @param  publisher the reactive result to await.
     * @return           the emitted element, or {@code null} when the publisher completes empty.
     */
    public static <T> @Nullable T await(final Flow.Publisher<T> publisher) {

        return await(publisher, CallBlocking.defaultTimeout());
    }

    /**
     * Awaits the single element the publisher emits, waiting at most the given time.
     *
     * @param  <T>       The element type.
     * @param  publisher the reactive result to await.
     * @param  timeout   the longest to wait for the element.
     * @return           the emitted element, or {@code null} when the publisher completes empty.
     */
    public static <T> @Nullable T await(final Flow.Publisher<T> publisher, final Duration timeout) {

        return CallBlocking.await(AWAITED, Mono.from(ReactorFlow.toFlux(publisher)), timeout);
    }

    /**
     * Awaits completion of a publisher that emits no value, such as a delete, waiting at most the call timeout.
     *
     * {@snippet :
     * ReactiveFrontendBridge.awaitCompletion(delegate.deleteById(id));
     * }
     *
     * @param publisher the reactive result to await.
     */
    public static void awaitCompletion(final Flow.Publisher<?> publisher) {

        awaitCompletion(publisher, CallBlocking.defaultTimeout());
    }

    /**
     * Awaits completion of a publisher that emits no value, waiting at most the given time.
     *
     * @param publisher the reactive result to await.
     * @param timeout   the longest to wait for completion.
     */
    public static void awaitCompletion(final Flow.Publisher<?> publisher, final Duration timeout) {

        CallBlocking.await(AWAITED, ReactorFlow.toFlux(publisher).then(), timeout);
    }
}
