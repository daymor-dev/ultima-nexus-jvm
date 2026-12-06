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

import java.util.Objects;

/**
 * The outcome of evaluating one flag against one subject.
 *
 * <p>
 * Pairs the answer with {@linkplain FlagReason why it was reached}, so a
 * feature that unexpectedly fails to appear can be traced to the rule
 * that excluded it rather than guessed at. The framework tags flag
 * metrics with the reason for exactly this purpose.
 * </p>
 *
 * {@snippet :
 * FlagDecision decision = featureFlags.evaluate("new-checkout", FlagContext.forTenant("acme"));
 *
 * if (decision.enabled()) {
 *
 *     // serve the new checkout
 * }
 * }
 *
 * @param  flag    the evaluated flag name.
 * @param  enabled whether the capability is on for the subject.
 * @param  reason  why the decision was reached.
 * @author         Malcolm Rozé
 * @see            FeatureFlagPort
 * @see            FlagReason
 * @since          0.9.0
 */
public record FlagDecision(String flag, boolean enabled, FlagReason reason) {

    /**
     * Creates a decision, rejecting the {@code null} components.
     *
     * @param flag    the evaluated flag name.
     * @param enabled whether the capability is on for the subject.
     * @param reason  why the decision was reached.
     */
    public FlagDecision {

        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(reason, "reason");
    }

    /**
     * Creates an enabled decision.
     *
     * @param  flag the evaluated flag name.
     * @return      the decision.
     */
    public static FlagDecision on(final String flag) {

        return new FlagDecision(flag, true, FlagReason.ENABLED);
    }

    /**
     * Creates a disabled decision carrying the rule that excluded the
     * subject.
     *
     * @param  flag   the evaluated flag name.
     * @param  reason why the capability is off.
     * @return        the decision.
     */
    public static FlagDecision off(final String flag, final FlagReason reason) {

        return new FlagDecision(flag, false, reason);
    }

    /**
     * Creates the decision applied when no rule defines the flag.
     *
     * @param  flag         the evaluated flag name.
     * @param  defaultValue the declared default.
     * @return              the decision.
     */
    public static FlagDecision notFound(final String flag, final boolean defaultValue) {

        return new FlagDecision(flag, defaultValue, FlagReason.NOT_FOUND);
    }

    /**
     * Creates the decision applied when the backend could not be
     * consulted.
     *
     * @param  flag         the evaluated flag name.
     * @param  defaultValue the declared default.
     * @return              the decision.
     */
    public static FlagDecision error(final String flag, final boolean defaultValue) {

        return new FlagDecision(flag, defaultValue, FlagReason.ERROR);
    }
}
