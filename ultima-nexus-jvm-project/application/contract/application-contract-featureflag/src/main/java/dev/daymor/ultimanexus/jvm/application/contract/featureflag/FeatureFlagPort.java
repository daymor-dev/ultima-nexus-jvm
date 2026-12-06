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

/**
 * The seam a gated capability is switched on or off through.
 *
 * <p>
 * Generated operations, business actions, and frontend affordances ask
 * this port whether a capability is available before exposing it, so a
 * feature can be turned off in production without a redeploy. The port
 * names no flag vendor: a config-driven backend serves the common case
 * with no extra infrastructure, and a managed backend implementing the
 * OpenFeature provider interface is a peer for percentage rollouts and
 * targeting rules.
 * </p>
 *
 * <p>
 * An evaluation MUST NOT fail the caller. When the backend is
 * unreachable an implementation returns the supplied default with
 * {@link FlagReason#ERROR} rather than throwing, because an outage in
 * the flag system must not take down the operations it merely gates.
 * Callers that need to react to that distinction read
 * {@link FlagDecision#reason()}.
 * </p>
 *
 * {@snippet :
 * FeatureFlagPort featureFlags = ...;
 *
 * if (featureFlags.isEnabled("new-checkout", FlagContext.forTenant("acme"))) {
 *
 *     // serve the new checkout
 * }
 *
 * FlagDecision decision = featureFlags.evaluate("new-checkout", FlagContext.EMPTY);
 * FlagReason why = decision.reason();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFeatureFlagPort
 * @see    FlagContext
 * @see    FlagDecision
 * @since  0.9.0
 */
public interface FeatureFlagPort {

    /**
     * Evaluates a flag against a subject, reporting the outcome and the
     * rule that produced it.
     *
     * @param  flag    the flag name.
     * @param  context the subject the decision is made against.
     * @return         the decision, never {@code null}.
     */
    FlagDecision evaluate(String flag, FlagContext context);

    /**
     * Indicates whether a capability is on for a subject.
     *
     * @param  flag    the flag name.
     * @param  context the subject the decision is made against.
     * @return         {@code true} when the capability is available.
     */
    default boolean isEnabled(final String flag, final FlagContext context) {

        return evaluate(flag, context).enabled();
    }

    /**
     * Indicates whether a capability is on, ignoring subject targeting.
     *
     * <p>
     * A convenience for a global switch. A flag carrying a tenant
     * allow-list or a partial rollout should be evaluated with a real
     * {@link FlagContext} instead, since an empty context has no
     * identity to narrow against.
     * </p>
     *
     * @param  flag the flag name.
     * @return      {@code true} when the capability is available.
     */
    default boolean isEnabled(final String flag) {

        return isEnabled(flag, FlagContext.EMPTY);
    }

    /**
     * Refuses to proceed unless a capability is on for a subject.
     *
     * <p>
     * The gate for surfaces that have no request to short-circuit — a
     * service call, a consumed message, a command-line invocation. The
     * web transports answer {@code 404} from a filter before a handler
     * runs; everywhere else the call has already begun, so the guard
     * raises {@link FeatureDisabledException} at the top of the operation
     * instead. Both report a gated operation as absent.
     * </p>
     *
     * {@snippet :
     *
     * public void placeOrder(final Order order) {
     *
     *     featureFlags.requireEnabled("new-checkout", FlagContext.forTenant(tenant));
     *     repository.save(order);
     * }
     * }
     *
     * @param  flag                     the flag name.
     * @param  context                  the subject the decision is made
     *                                  against.
     * @throws FeatureDisabledException when the capability is off.
     */
    default void requireEnabled(final String flag, final FlagContext context) {

        final FlagDecision decision = evaluate(flag, context);

        if (!decision.enabled()) {

            throw new FeatureDisabledException(decision);
        }
    }

    /**
     * Refuses to proceed unless a capability is on, ignoring subject
     * targeting.
     *
     * @param  flag                     the flag name.
     * @throws FeatureDisabledException when the capability is off.
     */
    default void requireEnabled(final String flag) {

        requireEnabled(flag, FlagContext.EMPTY);
    }
}
