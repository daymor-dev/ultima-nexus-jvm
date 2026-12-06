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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFeatureFlagPort;

/**
 * Serves reactive flag evaluations from a blocking backend.
 *
 * <p>
 * A configuration-backed evaluation is an in-memory map lookup and a
 * hash — it neither blocks nor touches the network, so wrapping it is
 * honest rather than a thread-hiding trick. This adapter exists so the
 * reactive stack can depend on {@link ReactiveFeatureFlagPort} without
 * caring which backend is installed; a managed backend that really does
 * make a network call supplies its own non-blocking implementation of
 * the same port instead of being wrapped here.
 * </p>
 *
 * <p>
 * Each publisher emits exactly one decision and completes, so a
 * subscriber can compose it with {@code Mono.from(...)} without
 * worrying about an unbounded stream.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFeatureFlagPort reactive = new DelegatingReactiveFeatureFlagPort(featureFlags);
 *
 * Flow.Publisher<FlagDecision> decision = reactive.evaluate("new-checkout", FlagContext.forTenant("acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFeatureFlagPort
 * @see    FeatureFlagPort
 * @since  0.9.0
 */
public class DelegatingReactiveFeatureFlagPort implements ReactiveFeatureFlagPort {

    /** The blocking backend evaluations are delegated to. */
    private final FeatureFlagPort delegate;

    /**
     * Creates a reactive view over a blocking backend.
     *
     * @param delegate the blocking feature-flag backend.
     */
    public DelegatingReactiveFeatureFlagPort(final FeatureFlagPort delegate) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public Flow.Publisher<FlagDecision> evaluate(final String flag, final FlagContext context) {

        return just(delegate.evaluate(flag, context));
    }

    @Override
    public Flow.Publisher<Boolean> enabledStream(final String flag, final FlagContext context) {

        return just(delegate.evaluate(flag, context).enabled());
    }

    private static <T> Flow.Publisher<T> just(final T value) {

        return subscriber -> {

            final SubmissionPublisher<T> publisher = new SubmissionPublisher<>(Runnable::run, 1);
            publisher.subscribe(subscriber);
            publisher.submit(value);
            publisher.close();
        };
    }
}
