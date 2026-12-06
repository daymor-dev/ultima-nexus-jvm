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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

/**
 * Presents an in-memory {@link ServiceResolverPort} as a
 * {@link ReactiveServiceResolverPort}.
 *
 * <p>
 * Exists for the one case where wrapping a blocking resolver is safe: a
 * backend that answers from memory rather than over the network — the
 * static configured resolver being the framework's own example. Such a
 * lookup performs no I/O, so publishing its already-computed answer costs
 * the event loop nothing.
 * </p>
 *
 * <p>
 * A registry-backed resolver must <em>not</em> be adapted this way. Its
 * lookup is a network round trip, and running that on an event-loop thread
 * is exactly the stall a reactive application exists to avoid; those
 * backends implement {@link ReactiveServiceResolverPort} natively instead.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveServiceResolverPort reactive = new BlockingServiceResolverAdapter(staticResolver);
 *
 * Flow.Publisher<ServiceInstance> instance = reactive.resolve("billing");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceResolverPort
 * @since  0.9.0
 */
public final class BlockingServiceResolverAdapter implements ReactiveServiceResolverPort {

    /** The in-memory resolver whose answers are published. */
    private final ServiceResolverPort delegate;

    /**
     * Creates a reactive view over an in-memory resolver.
     *
     * @param resolver the in-memory resolver, never {@code null}.
     */
    public BlockingServiceResolverAdapter(final ServiceResolverPort resolver) {

        this.delegate = Objects.requireNonNull(resolver, "resolver");
    }

    @Override
    public Flow.Publisher<List<ServiceInstance>> instances(final String service) {

        return deferred(() -> delegate.instances(service));
    }

    @Override
    public Flow.Publisher<ServiceInstance> resolve(final String service) {

        return deferred(() -> delegate.resolve(service));
    }

    private static <T> Flow.Publisher<T> deferred(final Supplier<T> supplier) {

        return subscriber -> subscriber.onSubscribe(new DeferredSubscription<>(subscriber, supplier));
    }

    /**
     * A subscription emitting exactly one value, computed only once the
     * subscriber requests it.
     *
     * <p>
     * The value is produced lazily rather than up front so a resolution
     * failure reaches the subscriber as {@code onError}; computing it
     * eagerly would raise the exception before anyone had subscribed, where
     * the reactive contract has no way to deliver it.
     * </p>
     *
     * @param <T> the emitted value type.
     */
    private static final class DeferredSubscription<T> implements Flow.Subscription {

        /** The subscriber the value is delivered to. */
        private final Flow.Subscriber<? super T> subscriber;

        /** The lazily invoked value source. */
        private final Supplier<T> supplier;

        /** Whether the value has been delivered or the stream cancelled. */
        private boolean terminated;

        DeferredSubscription(final Flow.Subscriber<? super T> target, final Supplier<T> source) {

            this.subscriber = target;
            this.supplier = source;
        }

        @Override
        public void request(final long count) {

            if (terminated) {

                return;
            }
            terminated = true;

            if (count <= 0) {

                subscriber.onError(new IllegalArgumentException("Requested count must be positive but was " + count));
                return;
            }

            try {

                subscriber.onNext(supplier.get());
                subscriber.onComplete();
            } catch (final ServiceUnavailableException exception) {

                subscriber.onError(exception);
            }
        }

        @Override
        public void cancel() {

            terminated = true;
        }
    }
}
