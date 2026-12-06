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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.concurrent.Flow;

/**
 * The reactive peer of {@link FeatureFlagPort}.
 *
 * <p>
 * Returns a {@link Flow.Publisher} for each evaluation so a gated
 * operation composes into a reactive pipeline without blocking a thread
 * waiting on a managed backend's network call. The publisher emits
 * exactly one decision and completes.
 * </p>
 *
 * <p>
 * The contract stays on {@link Flow}, the JDK's own publisher type, so
 * the reactive surface carries no Reactor types into the core; an
 * infrastructure adapter bridges to {@code Mono} at the boundary.
 * </p>
 *
 * <p>
 * The subject's tenant reaches this port through the reactive tenant
 * context rather than a thread-local, because on a reactive stack the
 * thread serving a request is not the thread that accepted it — a
 * thread-confined tenant would read empty here and silently widen a
 * tenant-scoped flag beyond its allow-list.
 * </p>
 *
 * {@snippet :
 * ReactiveFeatureFlagPort featureFlags = ...;
 *
 * Flow.Publisher<FlagDecision> decision
 *     = featureFlags.evaluate("new-checkout", FlagContext.forTenant("acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagPort
 * @see    FlagContext
 * @since  0.9.0
 */
public interface ReactiveFeatureFlagPort {

    /**
     * Evaluates a flag against a subject, emitting one decision.
     *
     * @param  flag    the flag name.
     * @param  context the subject the decision is made against.
     * @return         a publisher emitting exactly one decision.
     */
    Flow.Publisher<FlagDecision> evaluate(String flag, FlagContext context);

    /**
     * Emits whether a capability is on for a subject.
     *
     * <p>
     * Named for the publisher it returns rather than the verdict inside
     * it, so a caller cannot mistake the subscription for the answer —
     * the publisher is truthy whether the flag is on or off.
     * </p>
     *
     * @param  flag    the flag name.
     * @param  context the subject the decision is made against.
     * @return         a publisher emitting exactly one verdict.
     */
    Flow.Publisher<Boolean> enabledStream(String flag, FlagContext context);
}
