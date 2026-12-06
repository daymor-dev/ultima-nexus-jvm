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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import java.io.Serial;
import java.time.Duration;
import java.util.Objects;

/**
 * Thrown when an admitted call exceeds its policy's call-timeout budget and is
 * abandoned.
 *
 * <p>
 * A timeout bounds how long one call may hold a bulkhead permit. Without it a
 * single stalled dependency drains every permit and the bulkhead stops
 * protecting anything — the limit is still enforced, but nothing ever leaves.
 * Abandoning the call returns the permit so the operation keeps serving.
 * </p>
 *
 * <p>
 * The framework abandons the <em>waiting</em>, not necessarily the work: an
 * imperative call already running on a thread is interrupted, while a reactive
 * pipeline is cancelled. Either way the caller is released at the budget, so a
 * slow dependency degrades this one operation rather than the whole service.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     gate.call(policy, operation);
 * } catch (OperationTimedOutException e) {
 *
 *     log.warn("policy {} timed out after {}", e.getPolicyName(), e.getBudget());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceGate
 * @see    ResiliencePolicy
 * @since  0.9.0
 */
public class OperationTimedOutException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 3_902_557_118_640_223_915L;

    /** The name of the policy whose budget was exceeded. */
    private final String policyName;

    /** The exceeded call-timeout budget. */
    private final Duration budget;

    /**
     * Constructs the exception for a call that exceeded its budget.
     *
     * @param policyName the policy whose budget was exceeded.
     * @param budget     the exceeded call-timeout budget.
     */
    public OperationTimedOutException(final String policyName, final Duration budget) {

        super("Operation exceeded its time budget");
        this.policyName = Objects.requireNonNull(policyName, "policyName");
        this.budget = Objects.requireNonNull(budget, "budget");
    }

    /**
     * The name of the policy whose call timeout abandoned this call.
     *
     * @return the policy name; never blank
     */
    public String getPolicyName() {

        return policyName;
    }

    /**
     * The call-timeout budget the abandoned call exceeded.
     *
     * @return the budget; never {@code null}
     */
    public Duration getBudget() {

        return budget;
    }
}
