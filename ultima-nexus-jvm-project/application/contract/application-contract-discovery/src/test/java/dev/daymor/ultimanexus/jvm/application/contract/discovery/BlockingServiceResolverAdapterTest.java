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
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BlockingServiceResolverAdapter}, covering value
 * delivery to a subscriber, failure delivered as {@code onError} rather
 * than thrown, and the laziness that makes that possible.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlockingServiceResolverAdapterTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The configured base URL. */
    private static final String BASE_URL = "https://billing.internal";

    @Test
    void shouldEmitTheResolvedInstanceWhenTheServiceIsConfigured() {

        final ReactiveServiceResolverPort resolver = new BlockingServiceResolverAdapter(
            new StaticServiceResolver(Map.of(BILLING, List.of(BASE_URL)), new RoundRobinInstanceSelector()));

        final CapturingSubscriber<ServiceInstance> subscriber = subscribe(resolver.resolve(BILLING));

        assertThat(subscriber.value()).isNotNull();
        assertThat(subscriber.value().baseUrl()).isEqualTo(BASE_URL);
        assertThat(subscriber.completed()).isTrue();
    }

    @Test
    void shouldEmitTheInstanceListWhenTheServiceIsConfigured() {

        final ReactiveServiceResolverPort resolver = new BlockingServiceResolverAdapter(
            new StaticServiceResolver(Map.of(BILLING, List.of(BASE_URL)), new RoundRobinInstanceSelector()));

        final CapturingSubscriber<List<ServiceInstance>> subscriber = subscribe(resolver.instances(BILLING));

        assertThat(subscriber.value()).hasSize(1);
    }

    @Test
    void shouldSignalErrorWhenTheServiceCannotBeResolved() {

        final ReactiveServiceResolverPort resolver
            = new BlockingServiceResolverAdapter(new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector()));

        final CapturingSubscriber<ServiceInstance> subscriber = subscribe(resolver.resolve(BILLING));

        assertThat(subscriber.error()).isInstanceOf(ServiceUnavailableException.class);
        assertThat(subscriber.value()).isNull();
    }

    @Test
    void shouldNotResolveUntilTheSubscriberRequests() {

        final AtomicBoolean resolved = new AtomicBoolean();
        final ReactiveServiceResolverPort resolver
            = new BlockingServiceResolverAdapter(new RecordingResolver(resolved));

        final Flow.Publisher<ServiceInstance> publisher = resolver.resolve(BILLING);

        assertThat(resolved).isFalse();
        subscribe(publisher);
        assertThat(resolved).isTrue();
    }

    private static <T> CapturingSubscriber<T> subscribe(final Flow.Publisher<T> publisher) {

        final CapturingSubscriber<T> subscriber = new CapturingSubscriber<>();
        publisher.subscribe(subscriber);
        return subscriber;
    }

    /**
     * A resolver recording that it was asked, so laziness can be asserted.
     */
    private static final class RecordingResolver implements ServiceResolverPort {

        /** Set when a resolution is actually performed. */
        private final AtomicBoolean resolved;

        RecordingResolver(final AtomicBoolean flag) {

            this.resolved = flag;
        }

        @Override
        public List<ServiceInstance> instances(final String service) {

            resolved.set(true);
            return List.of(ServiceInstance.of(service, BASE_URL));
        }

        @Override
        public ServiceInstance resolve(final String service) {

            resolved.set(true);
            return ServiceInstance.of(service, BASE_URL);
        }
    }

    /**
     * A subscriber capturing the single emitted value, completion, or error.
     *
     * @param <T> the emitted value type.
     */
    private static final class CapturingSubscriber<T> implements Flow.Subscriber<T> {

        /** The captured value, if one was emitted. */
        private final AtomicReference<@Nullable T> capturedValue = new AtomicReference<>();

        /** The captured failure, if one was signalled. */
        private final AtomicReference<@Nullable Throwable> capturedError = new AtomicReference<>();

        /** Whether the stream completed normally. */
        private final AtomicBoolean capturedCompletion = new AtomicBoolean();

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(1);
        }

        @Override
        public void onNext(final T item) {

            capturedValue.set(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            capturedError.set(throwable);
        }

        @Override
        public void onComplete() {

            capturedCompletion.set(true);
        }

        @Nullable
        T value() {

            return capturedValue.get();
        }

        @Nullable
        Throwable error() {

            return capturedError.get();
        }

        boolean completed() {

            return capturedCompletion.get();
        }
    }
}
