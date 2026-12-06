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

import java.io.Serial;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * Thrown when a caller reaches an operation whose flag is off.
 *
 * <p>
 * Carries the flag name and the reason so the framework's exception
 * handling can render a problem detail an operator can act on, and so
 * the decision that closed the door is visible in logs without
 * re-evaluating it.
 * </p>
 *
 * <p>
 * A gated operation is reported as absent rather than forbidden, which
 * is why this extends {@link NotFoundException} rather than defining a
 * status of its own: a disabled capability is not an authorisation
 * failure, and telling a caller that a hidden feature exists but is
 * switched off discloses unreleased work. Extending the framework's
 * not-found exception makes every transport that already maps that
 * exception — REST, messaging, and the command line — report a gated
 * operation as absent without further wiring.
 * </p>
 *
 * {@snippet :
 * FlagDecision decision = featureFlags.evaluate("new-checkout", context);
 *
 * if (!decision.enabled()) {
 *
 *     throw new FeatureDisabledException(decision);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FlagDecision
 * @see    NotFoundException
 * @since  0.9.0
 */
public class FeatureDisabledException extends NotFoundException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** What a gated operation is reported as. */
    private static final String OPERATION = "Operation";

    /** The flag that was off. */
    private final String flag;

    /** Why the capability was unavailable. */
    private final FlagReason reason;

    /**
     * Creates an exception from the decision that closed the operation.
     *
     * <p>
     * The message deliberately names no flag: it reaches the caller, and
     * naming the flag would disclose the very capability the gate hides.
     * The flag and reason stay available to the application through the
     * accessors, for logging and for a problem detail an operator sees.
     * </p>
     *
     * @param decision the decision that disabled the capability.
     */
    public FeatureDisabledException(final FlagDecision decision) {

        super(OPERATION);
        this.flag = decision.flag();
        this.reason = decision.reason();
    }

    /**
     * Returns the flag that was off.
     *
     * @return the flag name.
     */
    public String getFlag() {

        return flag;
    }

    /**
     * Returns why the capability was unavailable.
     *
     * @return the reason.
     */
    public FlagReason getReason() {

        return reason;
    }
}
